package com.pulse.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record PasswordLoginRequest(
        @NotNull UUID tenantId,
        @NotBlank @Email String email,
        @NotBlank String password
) { }