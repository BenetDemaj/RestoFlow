package com.pulse.tables.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateTableRequest(
        @NotNull UUID locationId,
        UUID areaId,
        @NotBlank @Size(max = 20) String label,
        @Positive Integer seats
) { }