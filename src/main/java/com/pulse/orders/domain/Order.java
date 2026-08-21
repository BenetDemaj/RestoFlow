package com.pulse.orders.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class Order {

    /**
     * PA @UuidGenerator me qëllim.
     *
     * ID-ja vjen nga pajisja: handheld-i e krijon porosinë pa lidhje
     * interneti dhe i jep identitet menjëherë. Kur sinkronizohet, ne
     * e ruajmë të njëjtin ID — prandaj ritentimi nuk krijon dublikatë.
     */
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "order_number", nullable = false)
    private long orderNumber;

    @Column(name = "business_date", nullable = false)
    private LocalDate businessDate;

    @Column(name = "table_id")
    private UUID tableId;

    @Column(name = "order_type", nullable = false, length = 20)
    private String orderType = "DINE_IN";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.OPEN;

    @Column(name = "waiter_id")
    private UUID waiterId;

    @Column(name = "guest_count")
    private Integer guestCount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(name = "tax_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;

    @Column(name = "tip_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal tipTotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "cost_total", nullable = false, precision = 12, scale = 4)
    private BigDecimal costTotal = BigDecimal.ZERO;

    /**
     * Sa është arkëtuar deri tani. Kolonë e derivuar, e përditësuar
     * në të njëjtin transaksion me pagesën — që monitori i sallës të
     * mos i mbledhë pagesat nga e para për çdo tavolinë.
     */
    @Column(name = "paid_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal paidTotal = BigDecimal.ZERO;

    @Column(name = "opened_at", nullable = false)
    private OffsetDateTime openedAt = OffsetDateTime.now();

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "cancelled_by")
    private UUID cancelledBy;

    @Column(name = "cancelled_reason", columnDefinition = "text")
    private String cancelledReason;

    @Column(name = "client_created_at")
    private OffsetDateTime clientCreatedAt;

    @Column(name = "synced_at")
    private OffsetDateTime syncedAt;

    @Column(name = "device_id")
    private UUID deviceId;

    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderItem> items = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Order() {
    }

    public Order(UUID id, Tenant tenant, UUID locationId, long orderNumber,
                 LocalDate businessDate, UUID waiterId) {
        this.id = id;
        this.tenant = tenant;
        this.locationId = locationId;
        this.orderNumber = orderNumber;
        this.businessDate = businessDate;
        this.waiterId = waiterId;
        this.syncedAt = OffsetDateTime.now();
    }

    public void setTable(UUID tableId, Integer guestCount) {
        this.tableId = tableId;
        this.guestCount = guestCount;
    }

    public void setOrderType(String orderType) {
        if (orderType != null) this.orderType = orderType;
    }

    public void setOfflineMetadata(OffsetDateTime clientCreatedAt, UUID deviceId,
                                   String idempotencyKey) {
        this.clientCreatedAt = clientCreatedAt;
        this.deviceId = deviceId;
        this.idempotencyKey = idempotencyKey;
    }

    public void addItem(OrderItem item) {
        items.add(item);
    }

    /**
     * Rillogarit totalet nga rreshtat aktivë.
     *
     * Taksa MBLIDHET nga rreshtat, jo llogaritet mbi nëntotalin —
     * sepse produkte të ndryshme kanë norma të ndryshme. Një llogaritje
     * e vetme mbi totalin do të ishte e pasaktë sapo porosia të përmbajë
     * edhe ushqim edhe alkool.
     */
    public void recalculate() {
        BigDecimal newSubtotal = BigDecimal.ZERO;
        BigDecimal newTax = BigDecimal.ZERO;

        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.VOID) {
                continue;
            }
            newSubtotal = newSubtotal.add(item.getLineTotal());
            newTax = newTax.add(item.getTaxAmount());
        }

        this.subtotal = newSubtotal;
        this.taxTotal = newTax.setScale(2, RoundingMode.HALF_UP);
        this.total = newSubtotal.subtract(discountTotal).add(this.taxTotal);
    }

    /**
     * Ngrin koston për rreshtat e dërguar tani, pastaj rillogarit
     * totalin nga TË GJITHË rreshtat aktivë.
     *
     * Kur porosia dërgohet disa herë — pijet, ushqimi, ëmbëlsira —
     * kjo metodë thirret disa herë. Totali duhet të mbledhë edhe
     * kostot e ngrira më parë, jo vetëm ato të kësaj here.
     */
    public void applyCosts(Map<UUID, LineCost> costByLine) {
        for (OrderItem item : items) {
            LineCost cost = costByLine.get(item.getId());
            if (cost != null) {
                item.applyCost(cost);
            }
        }

        BigDecimal sum = BigDecimal.ZERO;
        for (OrderItem item : items) {
            if (item.getStatus() != OrderItemStatus.VOID) {
                sum = sum.add(item.getLineCost());
            }
        }
        this.costTotal = sum;
    }

    /** TRUE nëse ndonjë artikull s'ka recetë — marzhi është i pjesshëm. */
    public boolean hasUnknownCost() {
        boolean anyActive = false;

        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.VOID) {
                continue;
            }
            anyActive = true;

            if (item.getCostStatus() == CostStatus.PENDING
                    || item.getCostStatus() == CostStatus.NO_RECIPE) {
                return true;
            }
        }

        // Porosi bosh: s'ka çfarë të jetë e paplotë.
        return !anyActive ? false : false;
    }

    /**
     * Dërgimi i parë në kuzhinë. Kthen false nëse porosia ishte tashmë
     * e dërguar, që thirrja e dyfishtë të mos zbresë stokun dy herë.
     *
     * Mbahet për pajtueshmëri; rrjedha aktuale përdor markNewItemsSent().
     */
    public boolean markSent() {
        if (status != OrderStatus.OPEN) {
            return false;
        }
        this.status = OrderStatus.SENT;
        this.sentAt = OffsetDateTime.now();
        for (OrderItem item : items) {
            item.markSent();
        }
        return true;
    }

    /**
     * A ka artikuj që s'janë dërguar ende?
     *
     * Kur klienti porosit ëmbëlsirë pas ushqimit, porosia është tashmë
     * SENT — por artikujt e rinj janë NEW dhe presin dërgimin e tyre.
     */
    public boolean hasUnsentItems() {
        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.NEW) {
                return true;
            }
        }
        return false;
    }

    /**
     * Dërgon VETËM artikujt e padërguar dhe kthen listën e tyre.
     *
     * Ndryshe nga markSent(), kjo mund të thirret disa herë gjatë
     * jetës së një porosie — një herë për pijet, një për ushqimin,
     * një për ëmbëlsirën. Stoku zbritet vetëm për ata që kthehen këtu.
     *
     * Pa këtë ndarje, dërgimi i dytë do të zbriste sërish përbërësit
     * e ushqimit që tashmë ishte gatuar.
     */
    public List<OrderItem> markNewItemsSent() {
        List<OrderItem> justSent = new ArrayList<>();

        for (OrderItem item : items) {
            if (item.getStatus() == OrderItemStatus.NEW) {
                item.markSent();
                justSent.add(item);
            }
        }

        if (!justSent.isEmpty()) {
            if (status == OrderStatus.OPEN) {
                this.status = OrderStatus.SENT;
            }
            if (sentAt == null) {
                this.sentAt = OffsetDateTime.now();
            }
        }

        return justSent;
    }

    /**
     * Porosia pranon ndryshime vetëm sa kohë s'është mbyllur.
     * Pas pagesës, shtimi ose anulimi i artikujve do të thoshte
     * ndryshim i një fature tashmë të lëshuar.
     */
    public boolean acceptsChanges() {
        return status != OrderStatus.CLOSED && status != OrderStatus.CANCELLED;
    }

    /**
     * Regjistron një pagesë.
     *
     * Bakshishi mblidhet veçmas: nëse totali është 25 dhe klienti jep
     * 30 me 5 bakshish, porosia mbulohet me 25 — jo me 30. Përndryshe
     * një faturë e papaguar plotësisht do të dukej e mbyllur.
     */
    public void applyPayment(BigDecimal amount, BigDecimal tip) {
        this.paidTotal = this.paidTotal.add(amount);
        if (tip != null) {
            this.tipTotal = this.tipTotal.add(tip);
        }
    }

    public void reversePayment(BigDecimal amount, BigDecimal tip) {
        this.paidTotal = this.paidTotal.subtract(amount);
        if (tip != null) {
            this.tipTotal = this.tipTotal.subtract(tip);
        }
    }

    /**
     * Zbritja mbi gjithë faturën. Vlera negative e heq atë.
     * Zbritjet për rresht janë veçmas, brenda lineTotal të tyre.
     */
    public void applyOrderDiscount(BigDecimal amount) {
        this.discountTotal = this.discountTotal.add(amount);
        if (this.discountTotal.signum() < 0) {
            this.discountTotal = BigDecimal.ZERO;
        }
    }

    public BigDecimal balanceDue() {
        return total.subtract(paidTotal);
    }

    public boolean isFullyPaid() {
        return paidTotal.compareTo(total) >= 0;
    }

    public void close() {
        this.status = OrderStatus.CLOSED;
        this.closedAt = OffsetDateTime.now();
    }

    public void cancel(UUID userId, String reason) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledBy = userId;
        this.cancelledReason = reason;
        this.closedAt = OffsetDateTime.now();
    }

    public boolean isSent() {
        return sentAt != null;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getLocationId() { return locationId; }
    public long getOrderNumber() { return orderNumber; }
    public LocalDate getBusinessDate() { return businessDate; }
    public UUID getTableId() { return tableId; }
    public String getOrderType() { return orderType; }
    public OrderStatus getStatus() { return status; }
    public UUID getWaiterId() { return waiterId; }
    public Integer getGuestCount() { return guestCount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public BigDecimal getTaxTotal() { return taxTotal; }
    public BigDecimal getTipTotal() { return tipTotal; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getCostTotal() { return costTotal; }
    public BigDecimal getPaidTotal() { return paidTotal; }
    public OffsetDateTime getOpenedAt() { return openedAt; }
    public OffsetDateTime getSentAt() { return sentAt; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public List<OrderItem> getItems() { return List.copyOf(items); }
}