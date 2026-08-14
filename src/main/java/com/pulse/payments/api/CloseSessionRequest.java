package com.pulse.payments.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CloseSessionRequest(
        @NotNull @PositiveOrZero BigDecimal countedAmount,
        String note
) { }