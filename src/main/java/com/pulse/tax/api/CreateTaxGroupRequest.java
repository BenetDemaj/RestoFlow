package com.pulse.tax.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTaxGroupRequest(

        @NotBlank(message = "Kodi është i detyrueshëm")
        @Size(max = 40)
        String code,

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 120)
        String name,

        /** Grupi që merret kur produkti s'ka të vetin. */
        Boolean isDefault
) {
    public boolean asDefault() {
        return Boolean.TRUE.equals(isDefault);
    }
}