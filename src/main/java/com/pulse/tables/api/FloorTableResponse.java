package com.pulse.tables.api;

import com.pulse.tables.service.TableService.FloorTable;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Një tavolinë ashtu siç e sheh kamarieri.
 *
 * balanceDue dhe minutesOccupied janë llogaritur këtu, jo në klient:
 * dy ekrane të ndryshme s'duhet ta llogarisin të njëjtën gjë ndryshe.
 */
public record FloorTableResponse(
        UUID id,
        String label,
        String areaName,
        Integer seats,
        String status,
        UUID mergedIntoId,
        UUID assignedWaiterId,
        long minutesOccupied,
        UUID orderId,
        Long orderNumber,
        BigDecimal total,
        BigDecimal paid,
        BigDecimal balanceDue,
        boolean sentToKitchen
) {
    public static FloorTableResponse from(FloorTable f) {
        BigDecimal balance = (f.total() == null || f.paid() == null)
                ? null : f.total().subtract(f.paid());

        return new FloorTableResponse(
                f.table().getId(),
                f.table().getLabel(),
                f.areaName(),
                f.table().getSeats(),
                f.table().getStatus().name(),
                f.table().getMergedIntoId(),
                f.table().getAssignedWaiterId(),
                f.table().minutesOccupied(),
                f.orderId(),
                f.orderNumber(),
                f.total(),
                f.paid(),
                balance,
                f.sentToKitchen());
    }
}