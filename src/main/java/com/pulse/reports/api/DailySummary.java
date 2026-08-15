package com.pulse.reports.api;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pamja kryesore e dashboard-it: një ditë pune në një shifër të vetme. */
public record DailySummary(
        LocalDate businessDate,
        long orderCount,
        long guestCount,
        BigDecimal grossSales,
        BigDecimal discounts,
        BigDecimal netSales,
        BigDecimal taxTotal,
        BigDecimal tips,
        BigDecimal foodCost,
        /** Marzhi bruto në përqindje — shifra që pronari shikon e para. */
        BigDecimal grossMarginPct,
        /** Kostoja e ushqimit si përqindje e shitjes. Mbi 35% është alarm. */
        BigDecimal foodCostPct,
        BigDecimal averageTicket,
        /** FALSE nëse ndonjë artikull s'kishte recetë — kostoja është e pjesshme. */
        boolean costComplete
) { }