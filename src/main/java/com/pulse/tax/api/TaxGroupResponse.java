package com.pulse.tax.api;

import com.pulse.tax.domain.TaxGroup;

import java.util.UUID;

public record TaxGroupResponse(UUID id, String code, String name, boolean isDefault) {

    public static TaxGroupResponse from(TaxGroup g) {
        return new TaxGroupResponse(g.getId(), g.getCode(), g.getName(),
                g.isDefaultGroup());
    }
}