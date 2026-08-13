package com.pulse.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

/**
 * Terminali shfaq listën e stafit, punonjësi prek emrin e vet, pastaj
 * fut PIN-in. Prandaj dërgohet userId — sistemi e di kujt i takon PIN-i
 * para se ta verifikojë, dhe bën një krahasim BCrypt, jo pesëdhjetë.
 */
public record PinLoginRequest(
        @NotNull UUID userId,
        @NotBlank @Pattern(regexp = "\\d{4,6}") String pin
) { }