package com.pulse.users.api;

import com.pulse.users.domain.User;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        UUID tenantId,
        String fullName,
        String email,
        String status,
        boolean hasPassword,
        boolean hasPin,
        List<String> roles,
        OffsetDateTime lastLoginAt,
        OffsetDateTime createdAt
) {
    public static UserResponse from(User user, List<String> roleCodes) {
        return new UserResponse(
                user.getId(),
                user.getTenant().getId(),
                user.getFullName(),
                user.getEmail(),
                user.getStatus(),
                user.hasPassword(),
                user.hasPin(),
                roleCodes,
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }
}