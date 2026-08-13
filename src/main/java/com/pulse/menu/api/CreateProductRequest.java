package com.pulse.menu.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateProductRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @Size(max = 2000) String description,
        @Size(max = 60)   String sku,

        @NotNull(message = "Çmimi është i detyrueshëm")
        @DecimalMin(value = "0.00", message = "Çmimi nuk mund të jetë negativ")
        BigDecimal basePrice,

        UUID categoryId,
        UUID prepStationId,
        String imageUrl,
        int sortOrder,

        @Valid List<VariantRequest> variants
) {
    public record VariantRequest(
            @NotBlank @Size(max = 100) String name,
            BigDecimal priceDelta,
            boolean isDefault,
            int sortOrder
    ) { }
}