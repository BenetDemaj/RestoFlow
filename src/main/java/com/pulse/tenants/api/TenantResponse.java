package com.pulse.tenants.api;

import com.pulse.tenants.domain.Tenant;

import java.time.OffsetDateTime;
import java.util.UUID;

public record TenantResponse(
        UUID id,
        String name,
        String slug,
        String countryCode,
        String currencyCode,
        String status,
        OffsetDateTime createdAt
) {
    public static TenantResponse from(Tenant tenant) {
        return new TenantResponse(
                tenant.getId(),
                tenant.getName(),
                tenant.getSlug(),
                tenant.getCountryCode(),
                tenant.getCurrencyCode(),
                tenant.getStatus(),
                tenant.getCreatedAt()
        );
    }
}