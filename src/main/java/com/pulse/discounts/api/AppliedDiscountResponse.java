package com.pulse.discounts.api;

import com.pulse.discounts.domain.OrderDiscount;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AppliedDiscountResponse(
        UUID id,
        UUID orderItemId,
        String name,
        String discountType,
        BigDecimal value,
        BigDecimal amount,
        String reason,
        UUID appliedBy,
        UUID approvedBy,
        OffsetDateTime createdAt
) {
    public static AppliedDiscountResponse from(OrderDiscount d) {
        return new AppliedDiscountResponse(
                d.getId(), d.getOrderItemId(), d.getNameSnapshot(),
                d.getDiscountType().name(), d.getValue(), d.getAmount(),
                d.getReason(), d.getAppliedBy(), d.getApprovedBy(), d.getCreatedAt());
    }
}