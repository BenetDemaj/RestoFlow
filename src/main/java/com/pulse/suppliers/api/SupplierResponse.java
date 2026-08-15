package com.pulse.suppliers.api;

import com.pulse.suppliers.domain.Supplier;

import java.util.UUID;

public record SupplierResponse(
        UUID id, String name, String taxNumber, String email,
        String phone, String address, String paymentTerms, boolean active
) {
    public static SupplierResponse from(Supplier s) {
        return new SupplierResponse(
                s.getId(), s.getName(), s.getTaxNumber(), s.getEmail(),
                s.getPhone(), s.getAddress(), s.getPaymentTerms(), s.isActive());
    }
}