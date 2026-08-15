package com.pulse.reports.api;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** "Ku më shkuan 3 kg djathë sot" — rresht për rresht. */
public record MovementRow(
        UUID movementId,
        String ingredientName,
        BigDecimal quantityDelta,
        String movementType,
        String referenceType,
        UUID referenceId,
        BigDecimal unitCost,
        OffsetDateTime createdAt
) { }