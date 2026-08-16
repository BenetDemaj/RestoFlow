package com.pulse.tables.api;

import com.pulse.tables.domain.DiningTable;

import java.util.UUID;

public record TableResponse(
        UUID id, UUID locationId, UUID areaId, String label,
        Integer seats, String status, UUID mergedIntoId,
        UUID assignedWaiterId, long minutesOccupied, boolean active
) {
    public static TableResponse from(DiningTable t) {
        return new TableResponse(
                t.getId(), t.getLocationId(), t.getAreaId(), t.getLabel(),
                t.getSeats(), t.getStatus().name(), t.getMergedIntoId(),
                t.getAssignedWaiterId(), t.minutesOccupied(), t.isActive());
    }
}