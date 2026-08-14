package com.pulse.orders.domain;

import java.math.BigDecimal;

/** Kostoja e ngrirë e një rreshti, bashkë me arsyen e saj. */
public record LineCost(BigDecimal amount, CostStatus status) {

    public static LineCost costed(BigDecimal amount) {
        return new LineCost(amount == null ? BigDecimal.ZERO : amount, CostStatus.COSTED);
    }

    public static LineCost noRecipe() {
        return new LineCost(BigDecimal.ZERO, CostStatus.NO_RECIPE);
    }
}