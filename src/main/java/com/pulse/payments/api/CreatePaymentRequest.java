package com.pulse.payments.api;

import com.pulse.payments.domain.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePaymentRequest(

        @NotNull(message = "Metoda e pagesës është e detyrueshme")
        PaymentMethod method,

        @NotNull @Positive(message = "Shuma duhet të jetë pozitive")
        BigDecimal amount,

        @PositiveOrZero BigDecimal tipAmount,

        @Size(max = 80) String idempotencyKey,

        // Plotësohen nga terminali pas transaksionit — jo nga ne.
        @Size(max = 40)  String provider,
        @Size(max = 120) String providerTxnId,
        @Size(min = 4, max = 4) String cardLast4,
        @Size(max = 20)  String cardBrand,

        String note
) { }