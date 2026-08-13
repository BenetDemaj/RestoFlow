package com.pulse.orders.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CreateOrderRequest(

        /** ID-ja e gjeneruar nga pajisja. Null = e gjeneron serveri. */
        UUID orderId,

        @NotNull(message = "Lokacioni është i detyrueshëm")
        UUID locationId,

        UUID tableId,
        Integer guestCount,
        String orderType,

        /** Mbron nga dublikimi kur handheld-i ritenton pas ndërprerjes. */
        @Size(max = 80) String idempotencyKey,

        OffsetDateTime clientCreatedAt,
        UUID deviceId,

        @NotEmpty(message = "Porosia duhet të ketë së paku një artikull")
        @Valid
        List<ItemRequest> items
) {
    public record ItemRequest(
            @NotNull UUID productId,
            UUID variantId,
            @NotNull @Positive BigDecimal quantity,
            List<UUID> modifierIds,
            String note,
            @Size(max = 80) String clientItemKey
    ) { }
}