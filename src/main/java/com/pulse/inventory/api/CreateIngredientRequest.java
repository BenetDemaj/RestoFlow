package com.pulse.inventory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateIngredientRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @NotBlank(message = "Njësia bazë është e detyrueshme")
        @Pattern(regexp = "g|ml|pc", message = "Njësia duhet të jetë g, ml ose pc")
        String baseUnit,

        @Size(max = 80) String category,

        @PositiveOrZero BigDecimal lowStockThreshold,

        Integer shelfLifeDays,

        // Boolean, jo boolean: fusha opsionale duhet të pranojë mungesën.
        // Me primitiv, mosdërgimi i saj e ndalon kërkesën para controller-it.
        Boolean prepItem
) {
    /** Parazgjedhja kur klienti nuk e dërgon fare. */
    public boolean isPrepItem() {
        return Boolean.TRUE.equals(prepItem);
    }
}