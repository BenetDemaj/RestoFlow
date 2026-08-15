package com.pulse.suppliers.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Lidhja mes tekstit të faturës dhe përbërësit tonë.
 * packQuantity = sa njësi bazë ka një paketë e vetme.
 */
public record CreateMappingRequest(

        UUID supplierId,

        @NotNull(message = "Përbërësi është i detyrueshëm")
        UUID ingredientId,

        @Size(max = 300) String supplierText,
        @Size(max = 64)  String barcode,

        @NotNull @Positive(message = "Sasia e paketës duhet të jetë pozitive")
        BigDecimal packQuantity,

        @Size(max = 40) String packLabel
) { }