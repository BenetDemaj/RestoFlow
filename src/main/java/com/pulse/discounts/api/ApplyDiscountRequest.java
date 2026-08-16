package com.pulse.discounts.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ApplyDiscountRequest(

        @NotNull(message = "Zbritja është e detyrueshme")
        UUID discountId,

        /** I detyrueshëm vetëm kur zbritja vlen për një artikull. */
        UUID orderItemId,

        @Size(max = 500) String reason,

        /** Menaxheri që e miratoi, kur lloji e kërkon. */
        UUID approvedBy
) { }