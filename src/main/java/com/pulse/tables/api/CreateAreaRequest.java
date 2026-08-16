package com.pulse.tables.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateAreaRequest(
        @NotNull UUID locationId,
        @NotBlank @Size(max = 100) String name,
        Integer sortOrder
) {
    public int order() { return sortOrder == null ? 0 : sortOrder; }
}