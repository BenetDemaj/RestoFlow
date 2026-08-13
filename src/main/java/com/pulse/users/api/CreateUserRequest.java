package com.pulse.users.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateUserRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String fullName,

        @Email(message = "Email i pavlefshëm")
        @Size(max = 255)
        String email,

        @Size(min = 10, max = 100,
                message = "Fjalëkalimi duhet të ketë së paku 10 karaktere")
        String password,

        @Pattern(regexp = "\\d{4,6}", message = "PIN-i duhet të jetë 4-6 shifra")
        String pin,

        @NotBlank(message = "Roli është i detyrueshëm")
        String roleCode,

        UUID locationId
) { }