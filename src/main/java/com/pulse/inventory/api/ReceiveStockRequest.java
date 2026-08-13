package com.pulse.inventory.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record ReceiveStockRequest(
        @NotNull UUID locationId,
        @NotNull UUID ingredientId,
        @NotNull @Positive BigDecimal quantity,
        @PositiveOrZero BigDecimal unitCost,
        String note
) { }