package com.pulse.reports.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Gjendja e depos me alarmet — pamja që menaxheri hap çdo mëngjes. */
public record StockReport(
        UUID ingredientId,
        String name,
        String baseUnit,
        BigDecimal quantity,
        BigDecimal threshold,
        BigDecimal avgUnitCost,
        BigDecimal stockValue,
        /** OK, LOW, OUT */
        String alert
) { }