package com.pulse.discounts.api;

import com.pulse.discounts.domain.DiscountScope;
import com.pulse.discounts.domain.DiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateDiscountRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 120)
        String name,

        @NotNull(message = "Lloji është i detyrueshëm")
        DiscountType discountType,

        /** PERCENT: raport, 0.10 = 10%. AMOUNT: shumë fikse. */
        @NotNull
        @DecimalMin(value = "0.0001", message = "Vlera duhet të jetë pozitive")
        BigDecimal value,

        DiscountScope scope,

        Boolean requiresApproval,
        Boolean requiresReason,

        /** Tavan mbrojtës — zbritja s'e kalon dot këtë shumë. */
        BigDecimal maxAmount
) {
    public boolean approvalRequired() { return Boolean.TRUE.equals(requiresApproval); }
    public boolean reasonRequired() { return Boolean.TRUE.equals(requiresReason); }
    public DiscountScope scopeOrDefault() {
        return scope == null ? DiscountScope.ORDER : scope;
    }
}