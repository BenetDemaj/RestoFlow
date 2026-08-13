package com.pulse.shared.security;

import java.util.Set;
import java.util.UUID;

/**
 * Identiteti i kërkesës aktuale, i nxjerrë nga token-i — kurrë nga URL-ja
 * ose nga trupi i kërkesës. Kjo është e vetmja burim i vërtetë për
 * "kush po e bën këtë kërkesë dhe për cilin tenant".
 */
public record CurrentUser(
        UUID userId,
        UUID tenantId,
        String fullName,
        Set<String> roles,
        Set<UUID> locationIds
) {
    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    /** Pronari dhe menaxheri pa lokacion të caktuar shohin të gjitha. */
    public boolean canAccessLocation(UUID locationId) {
        return locationIds.isEmpty() || locationIds.contains(locationId);
    }
}