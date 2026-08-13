package com.pulse.inventory.api;

import com.pulse.inventory.domain.Recipe;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RecipeResponse(
        UUID id,
        UUID productId,
        UUID variantId,
        UUID modifierId,
        UUID prepIngredientId,
        BigDecimal yieldQuantity,
        boolean active,
        List<Item> items
) {
    public record Item(UUID ingredientId, String ingredientName,
                       String baseUnit, BigDecimal quantity, BigDecimal wasteFactor) { }

    public static RecipeResponse from(Recipe r) {
        return new RecipeResponse(
                r.getId(), r.getProductId(), r.getVariantId(),
                r.getModifierId(), r.getPrepIngredientId(),
                r.getYieldQuantity(), r.isActive(),
                r.getItems().stream()
                        .map(i -> new Item(
                                i.getIngredient().getId(),
                                i.getIngredient().getName(),
                                i.getIngredient().getBaseUnit(),
                                i.getQuantity(),
                                i.getWasteFactor()))
                        .toList());
    }
}