package com.pulse.inventory.api;

import com.pulse.inventory.domain.StockLevel;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record StockLevelResponse(
        UUID ingredientId,
        String ingredientName,
        String baseUnit,
        BigDecimal quantity,
        BigDecimal avgUnitCost,
        BigDecimal stockValue,
        OffsetDateTime updatedAt
) {
    public static StockLevelResponse from(StockLevel level, String name, String unit) {
        return new StockLevelResponse(
                level.getIngredientId(), name, unit,
                level.getQuantity(), level.getAvgUnitCost(),
                level.getQuantity().multiply(level.getAvgUnitCost()),
                level.getUpdatedAt());
    }
}