package com.pulse.tax.api;

import com.pulse.tax.domain.TaxRate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TaxRateResponse(
        UUID id,
        UUID taxGroupId,
        UUID locationId,
        String jurisdictionLevel,
        String jurisdictionName,
        BigDecimal rate,
        /** E njëjta normë si përqindje — vetëm për shfaqje. */
        BigDecimal ratePercent,
        String appliesToType,
        boolean isCompound,
        LocalDate validFrom,
        LocalDate validTo
) {
    public static TaxRateResponse from(TaxRate r) {
        return new TaxRateResponse(
                r.getId(), r.getTaxGroupId(), r.getLocationId(),
                r.getJurisdictionLevel(), r.getJurisdictionName(),
                r.getRate(),
                r.getRate().multiply(BigDecimal.valueOf(100)),
                r.getAppliesToType(), r.isCompound(),
                r.getValidFrom(), r.getValidTo());
    }
}