package com.pulse.orders.api;

import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        long orderNumber,
        LocalDate businessDate,
        UUID locationId,
        UUID tableId,
        String orderType,
        String status,
        UUID waiterId,
        Integer guestCount,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal total,
        BigDecimal costTotal,
        BigDecimal margin,
        /** FALSE nëse ndonjë artikull s'ka recetë — marzhi është i pjesshëm. */
        boolean costComplete,
        OffsetDateTime openedAt,
        OffsetDateTime sentAt,
        OffsetDateTime closedAt,
        List<ItemResponse> items
) {
    public record ItemResponse(
            UUID id,
            UUID productId,
            UUID variantId,
            String productName,
            String variantName,
            BigDecimal unitPrice,
            BigDecimal unitCost,
            BigDecimal lineCost,
            String costStatus,
            BigDecimal quantity,
            BigDecimal lineTotal,
            String status,
            String note,
            UUID prepStationId,
            OffsetDateTime sentAt,
            List<ModifierResponse> modifiers
    ) { }

    public record ModifierResponse(UUID modifierId, String name, BigDecimal priceDelta) { }

    public static OrderResponse from(Order o) {
        // Marzhi bruto: sa përqind e shitjes mbetet pas kostos së ushqimit.
        BigDecimal margin = BigDecimal.ZERO;
        if (o.getSubtotal().signum() > 0) {
            margin = o.getSubtotal().subtract(o.getCostTotal())
                    .divide(o.getSubtotal(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
        }

        return new OrderResponse(
                o.getId(), o.getOrderNumber(), o.getBusinessDate(),
                o.getLocationId(), o.getTableId(), o.getOrderType(),
                o.getStatus().name(), o.getWaiterId(), o.getGuestCount(),
                o.getSubtotal(), o.getDiscountTotal(), o.getTaxTotal(),
                o.getTotal(), o.getCostTotal(), margin,
                !o.hasUnknownCost(),
                o.getOpenedAt(), o.getSentAt(), o.getClosedAt(),
                o.getItems().stream().map(OrderResponse::itemOf).toList()
        );
    }

    private static ItemResponse itemOf(OrderItem i) {
        return new ItemResponse(
                i.getId(), i.getProductId(), i.getVariantId(),
                i.getProductName(), i.getVariantName(),
                i.getUnitPrice(), i.getUnitCost(), i.getLineCost(),
                i.getCostStatus().name(),
                i.getQuantity(), i.getLineTotal(), i.getStatus().name(),
                i.getNote(), i.getPrepStationId(), i.getSentAt(),
                i.getModifiers().stream()
                        .map(m -> new ModifierResponse(
                                m.getModifierId(), m.getModifierName(), m.getPriceDelta()))
                        .toList()
        );
    }
}