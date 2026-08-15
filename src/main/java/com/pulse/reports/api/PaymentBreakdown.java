package com.pulse.reports.api;

import java.math.BigDecimal;

public record PaymentBreakdown(
        String method,
        long count,
        BigDecimal amount,
        BigDecimal tips
) { }