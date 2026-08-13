package com.pulse.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Saktësisht një nga productId / modifierId / prepIngredientId.
 * variantId mbushet vetëm bashkë me productId — dhe atëherë kjo recetë
 * mbivendos atë bazë për masën e caktuar (pica e madhe ha më shumë miell).
 */
public record CreateRecipeRequest(

        UUID productId,
        UUID variantId,
        UUID modifierId,
        UUID prepIngredientId,

        /** Sa njësi bazë prodhon një grumbull — vetëm për prep items. */
        BigDecimal yieldQuantity,

        @NotEmpty(message = "Receta duhet të ketë së paku një përbërës")
        @Valid
        List<RecipeItemRequest> items
) {
    public record RecipeItemRequest(
            @NotNull UUID ingredientId,
            @NotNull @Positive(message = "Sasia duhet të jetë pozitive") BigDecimal quantity,
            @PositiveOrZero BigDecimal wasteFactor
    ) { }
}