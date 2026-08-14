package com.pulse.kitchen.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Një biletë kuzhine: çfarë duhet gatuar dhe që kur pret. */
public record KitchenTicket(
        UUID orderId,
        long orderNumber,
        String orderType,
        UUID tableId,
        UUID locationId,
        OffsetDateTime sentAt,
        /** Sekonda që kur porosia hyri në kuzhinë — ngjyra e alarmit. */
        long waitingSeconds,
        List<TicketItem> items
) {
    public record TicketItem(
            UUID itemId,
            String productName,
            String variantName,
            java.math.BigDecimal quantity,
            String status,
            String note,
            List<String> modifiers
    ) { }
}