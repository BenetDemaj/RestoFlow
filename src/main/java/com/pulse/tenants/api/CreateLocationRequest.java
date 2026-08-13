package com.pulse.tenants.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record CreateLocationRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @Size(max = 200) String addressLine1,
        @Size(max = 100) String city,
        @Size(max = 100) String county,
        @Size(max = 10)  String stateCode,
        @Size(max = 20)  String postalCode,
        @Size(max = 64)  String timezone,

        LocalTime businessDayStart
) { }