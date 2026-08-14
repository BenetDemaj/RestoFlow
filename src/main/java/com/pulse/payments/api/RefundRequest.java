package com.pulse.payments.api;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(
        @Positive BigDecimal amount,
        @Size(max = 500) String reason
) { }