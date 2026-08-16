package com.pulse.discounts.service;

import com.pulse.discounts.domain.Discount;
import com.pulse.discounts.domain.DiscountScope;
import com.pulse.discounts.domain.DiscountType;
import com.pulse.discounts.domain.OrderDiscount;
import com.pulse.discounts.repository.DiscountRepository;
import com.pulse.discounts.repository.OrderDiscountRepository;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderItem;
import com.pulse.orders.domain.OrderStatus;
import com.pulse.orders.repository.OrderRepository;
import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class DiscountService {

    private final DiscountRepository discounts;
    private final OrderDiscountRepository applied;
    private final OrderRepository orders;
    private final TenantRepository tenants;

    public DiscountService(DiscountRepository discounts, OrderDiscountRepository applied,
                           OrderRepository orders, TenantRepository tenants) {
        this.discounts = discounts;
        this.applied = applied;
        this.orders = orders;
        this.tenants = tenants;
    }

    /** Kush dha sa zbritje — rreshti i raportit të abuzimit. */
    public record DiscountByUser(UUID userId, String fullName, long count,
                                 BigDecimal total, long withoutApproval) { }

    // ---------------- Llojet ----------------

    @Transactional
    public Discount create(UUID tenantId, String name, DiscountType type,
                           BigDecimal value, DiscountScope scope,
                           boolean requiresApproval, boolean requiresReason,
                           BigDecimal maxAmount) {

        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));

        if (discounts.existsByTenantIdAndName(tenantId, name)) {
            throw new DuplicateResourceException("Zbritja ekziston: " + name);
        }

        Discount discount = new Discount(tenant, name, type, value, scope);
        discount.setControls(requiresApproval, requiresReason, maxAmount);

        return discounts.save(discount);
    }

    @Transactional(readOnly = true)
    public List<Discount> list(UUID tenantId) {
        return discounts.findByTenantIdAndActiveTrueOrderByName(tenantId);
    }

    // ---------------- Zbatimi ----------------

    /**
     * ZBATIMI I NJË ZBRITJEJE.
     *
     * Rregullat e autorizimit janë të gjitha këtu, jo te controller-i:
     * një kontroll i shpërndarë nëpër shtresa është një kontroll që
     * dikush do ta anashkalojë pa dashje kur të shtojë një endpoint të ri.
     *
     * Zbritja lejohet vetëm mbi porosi të hapura. Pas mbylljes, ndryshimi
     * i totalit do të thoshte ndryshim i një fature tashmë të paguar —
     * dhe ajo bëhet me kthim pagese, jo me zbritje retroaktive.
     */
    @Transactional
    public Order apply(UUID tenantId, UUID orderId, UUID discountId,
                       UUID orderItemId, String reason,
                       UUID appliedBy, UUID approvedBy, boolean isManager) {

        Order order = requireOpenOrder(orderId, tenantId);
        Tenant tenant = tenants.getReferenceById(tenantId);

        Discount discount = discounts.findByIdAndTenantId(discountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Zbritja nuk u gjet: " + discountId));

        if (!discount.isActive()) {
            throw new IllegalStateException("Kjo zbritje nuk është më aktive");
        }

        if (discount.isRequiresReason() && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Kjo zbritje kërkon një arsye");
        }

        // Miratimi: ose e jep vetë një menaxher, ose duhet dikush tjetër.
        UUID approver = approvedBy;
        if (discount.isRequiresApproval()) {
            if (approver == null && isManager) {
                approver = appliedBy;
            }
            if (approver == null) {
                throw new AccessDeniedException(
                        "Kjo zbritje kërkon miratimin e një menaxheri");
            }
        }

        BigDecimal base;
        OrderItem item = null;

        if (discount.getScope() == DiscountScope.ITEM) {
            if (orderItemId == null) {
                throw new IllegalArgumentException(
                        "Kjo zbritje vlen për një artikull — mungon orderItemId");
            }
            item = order.getItems().stream()
                    .filter(i -> i.getId().equals(orderItemId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Artikulli nuk u gjet: " + orderItemId));
            base = item.getLineTotal();
        } else {
            // Baza është nëntotali pas zbritjeve ekzistuese: dy zbritje
            // 50% mbi 100 japin 75 total, jo 100 — përndryshe fatura
            // do të bëhej falas me dy zbatime.
            base = order.getSubtotal().subtract(order.getDiscountTotal());
        }

        if (base.signum() <= 0) {
            throw new IllegalStateException("Nuk ka bazë të mbetur për zbritje");
        }

        BigDecimal amount = discount.amountFor(base);

        /*
         * Zbritja kumulative nuk e kalon kurrë nëntotalin.
         *
         * Pa këtë kufi, disa zbatime të njëpasnjëshme e çojnë ushqimin
         * në zero ndërsa taksa mbetet — dhe fatura del me total që
         * përbëhet vetëm nga taksa mbi një shitje që u dha falas.
         */
        if (discount.getScope() == DiscountScope.ORDER) {
            BigDecimal remaining = order.getSubtotal().subtract(order.getDiscountTotal());
            if (amount.compareTo(remaining) > 0) {
                amount = remaining;
            }
        }

        applied.save(new OrderDiscount(
                tenant, orderId, orderItemId, discount,
                discount.getName(), discount.getDiscountType(), discount.getValue(),
                amount, reason, appliedBy, approver));

        if (item != null) {
            item.applyDiscount(amount);
        } else {
            order.applyOrderDiscount(amount);
        }

        order.recalculate();
        return orders.save(order);
    }

    /**
     * Heqja e një zbritjeje.
     *
     * Lejohet vetëm sa kohë porosia është e hapur, dhe vetëm nga
     * menaxherët — përndryshe do të ishte rrugë e thjeshtë për të
     * fshirë gjurmën e një zbritjeje të dyshimtë.
     */
    @Transactional
    public Order remove(UUID tenantId, UUID orderId, UUID orderDiscountId) {
        Order order = requireOpenOrder(orderId, tenantId);

        OrderDiscount record = applied.findByIdAndTenantId(orderDiscountId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Zbritja nuk u gjet: " + orderDiscountId));

        if (!record.getOrderId().equals(orderId)) {
            throw new ResourceNotFoundException("Zbritja nuk i takon kësaj porosie");
        }

        if (record.getOrderItemId() != null) {
            order.getItems().stream()
                    .filter(i -> i.getId().equals(record.getOrderItemId()))
                    .findFirst()
                    .ifPresent(i -> i.applyDiscount(record.getAmount().negate()));
        } else {
            order.applyOrderDiscount(record.getAmount().negate());
        }

        applied.delete(record);
        order.recalculate();
        return orders.save(order);
    }

    @Transactional(readOnly = true)
    public List<OrderDiscount> forOrder(UUID orderId) {
        return applied.findByOrderIdOrderByCreatedAt(orderId);
    }

    // ---------------- Raporti ----------------

    @Transactional(readOnly = true)
    public List<DiscountByUser> byUser(UUID tenantId, OffsetDateTime from,
                                       OffsetDateTime to) {
        return applied.abuseReport(tenantId, from, to).stream()
                .map(r -> new DiscountByUser(
                        UUID.fromString(String.valueOf(r[0])),
                        (String) r[1],
                        ((Number) r[2]).longValue(),
                        (BigDecimal) r[3],
                        ((Number) r[4]).longValue()))
                .toList();
    }

    // ---------------- ndihmëse ----------------

    private Order requireOpenOrder(UUID orderId, UUID tenantId) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));

        // Modifikuesit ngarkohen brenda transaksionit: OrderResponse i
        // lexon te controller-i, ku sesioni është mbyllur tashmë.
        orders.fetchModifiers(List.of(order.getId()));

        if (order.getStatus() == OrderStatus.CLOSED
                || order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException(
                    "Porosia është mbyllur — zbritjet nuk ndryshohen retroaktivisht");
        }
        return order;
    }
}