package com.pulse.tenants.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTenantRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @NotBlank(message = "Slug-u është i detyrueshëm")
        @Size(max = 80)
        @Pattern(regexp = "[a-z0-9-]+",
                message = "Lejohen vetëm shkronja të vogla, numra dhe vizë")
        String slug
) { }