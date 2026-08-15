package com.pulse.reports.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Cili produkt sjell më shumë para — jo cili shitet më shumë. */
public record ProductPerformance(
        UUID productId,
        String productName,
        String variantName,
        BigDecimal quantitySold,
        BigDecimal revenue,
        BigDecimal cost,
        BigDecimal profit,
        BigDecimal marginPct,
        boolean costKnown
) { }