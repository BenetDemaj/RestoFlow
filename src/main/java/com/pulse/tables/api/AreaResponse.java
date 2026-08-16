package com.pulse.tables.api;

import com.pulse.tables.domain.DiningArea;
import com.pulse.tables.domain.DiningTable;

import java.util.UUID;

public record AreaResponse(UUID id, UUID locationId, String name, int sortOrder) {
    public static AreaResponse from(DiningArea a) {
        return new AreaResponse(a.getId(), a.getLocationId(), a.getName(), a.getSortOrder());
    }
}