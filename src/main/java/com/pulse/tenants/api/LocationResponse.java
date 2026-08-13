package com.pulse.tenants.api;

import com.pulse.tenants.domain.Address;
import com.pulse.tenants.domain.Location;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

public record LocationResponse(
        UUID id,
        UUID tenantId,
        String name,
        Address address,
        String timezone,
        LocalTime businessDayStart,
        String status,
        OffsetDateTime createdAt
) {
    public static LocationResponse from(Location location) {
        return new LocationResponse(
                location.getId(),
                // Nuk e inicializon proxy-n: Hibernate e mban ID-në brenda tij.
                location.getTenant().getId(),
                location.getName(),
                location.getAddress(),
                location.getTimezone(),
                location.getBusinessDayStart(),
                location.getStatus(),
                location.getCreatedAt()
        );
    }
}