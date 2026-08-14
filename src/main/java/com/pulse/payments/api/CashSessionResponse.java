package com.pulse.payments.api;

import com.pulse.payments.domain.CashSession;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CashSessionResponse(
        UUID id,
        UUID locationId,
        UUID openedBy,
        OffsetDateTime openedAt,
        BigDecimal openingFloat,
        OffsetDateTime closedAt,
        BigDecimal expectedAmount,
        BigDecimal countedAmount,
        /** Pozitive = tepricë, negative = mungesë. */
        BigDecimal variance,
        String status,
        String note
) {
    public static CashSessionResponse from(CashSession s) {
        return new CashSessionResponse(
                s.getId(), s.getLocationId(), s.getOpenedBy(), s.getOpenedAt(),
                s.getOpeningFloat(), s.getClosedAt(), s.getExpectedAmount(),
                s.getCountedAmount(), s.getVariance(), s.getStatus(), s.getNote());
    }
}