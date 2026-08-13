package com.pulse.auth.api;

import com.pulse.auth.service.AuthService.Tokens;

import java.util.List;
import java.util.UUID;

public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        UUID userId,
        String fullName,
        List<String> roles
) {
    public static TokenResponse from(Tokens t) {
        return new TokenResponse(t.accessToken(), t.refreshToken(), "Bearer",
                t.userId(), t.fullName(), t.roles());
    }
}