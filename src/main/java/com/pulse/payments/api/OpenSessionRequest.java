package com.pulse.payments.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record OpenSessionRequest(
        @NotNull UUID locationId,
        @PositiveOrZero BigDecimal openingFloat
) { }