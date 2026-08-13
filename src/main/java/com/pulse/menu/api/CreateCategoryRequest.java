package com.pulse.menu.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 120)
        String name,

        int sortOrder
) { }