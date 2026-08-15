package com.pulse.suppliers.api;

import com.pulse.suppliers.domain.SupplierProductMapping;

import java.math.BigDecimal;
import java.util.UUID;

public record MappingResponse(
        UUID id,
        UUID supplierId,
        String supplierName,
        UUID ingredientId,
        String ingredientName,
        String baseUnit,
        String supplierText,
        String barcode,
        BigDecimal packQuantity,
        String packLabel,
        BigDecimal lastUnitCost,
        /** Sa herë e ka vërtetuar një njeri — sa më lart, aq më i besueshëm. */
        int timesConfirmed
) {
    public static MappingResponse from(SupplierProductMapping m) {
        return new MappingResponse(
                m.getId(),
                m.getSupplier() == null ? null : m.getSupplier().getId(),
                m.getSupplier() == null ? null : m.getSupplier().getName(),
                m.getIngredient().getId(),
                m.getIngredient().getName(),
                m.getIngredient().getBaseUnit(),
                m.getSupplierText(),
                m.getBarcode(),
                m.getPackQuantity(),
                m.getPackLabel(),
                m.getLastUnitCost(),
                m.getTimesConfirmed());
    }
}