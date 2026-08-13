package com.pulse.inventory.api;

import com.pulse.inventory.domain.Ingredient;

import java.math.BigDecimal;
import java.util.UUID;

public record IngredientResponse(
        UUID id, String name, String baseUnit, String category,
        boolean prepItem, BigDecimal lowStockThreshold,
        Integer shelfLifeDays, boolean active
) {
    public static IngredientResponse from(Ingredient i) {
        return new IngredientResponse(
                i.getId(), i.getName(), i.getBaseUnit(), i.getCategory(),
                i.isPrepItem(), i.getLowStockThreshold(),
                i.getShelfLifeDays(), i.isActive());
    }
}