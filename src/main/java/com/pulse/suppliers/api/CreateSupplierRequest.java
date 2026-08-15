package com.pulse.suppliers.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSupplierRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @Size(max = 50)  String taxNumber,
        @Email @Size(max = 255) String email,
        @Size(max = 50)  String phone,
        String address,
        @Size(max = 60)  String paymentTerms
) { }