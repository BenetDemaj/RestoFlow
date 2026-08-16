package com.pulse.discounts.api;

import com.pulse.discounts.domain.Discount;

import java.math.BigDecimal;
import java.util.UUID;

public record DiscountResponse(
        UUID id,
        String name,
        String discountType,
        BigDecimal value,
        /** E njëjta vlerë si përqindje — vetëm për shfaqje. */
        BigDecimal valuePercent,
        String scope,
        boolean requiresApproval,
        boolean requiresReason,
        BigDecimal maxAmount,
        boolean active
) {
    public static DiscountResponse from(Discount d) {
        return new DiscountResponse(
                d.getId(), d.getName(), d.getDiscountType().name(), d.getValue(),
                d.getValue().multiply(BigDecimal.valueOf(100)),
                d.getScope().name(),
                d.isRequiresApproval(), d.isRequiresReason(),
                d.getMaxAmount(), d.isActive());
    }
}