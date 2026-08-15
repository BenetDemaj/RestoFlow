package com.pulse.tax.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateTaxRateRequest(

        @NotNull(message = "Grupi i taksës është i detyrueshëm")
        UUID taxGroupId,

        /** NULL = vlen për të gjitha lokacionet e tenantit. */
        UUID locationId,

        @NotBlank
        @Size(max = 20)
        String jurisdictionLevel,

        @NotBlank
        @Size(max = 120)
        String jurisdictionName,

        /** 0.0625 = 6.25%. Jo përqindje, por raport. */
        @NotNull
        @DecimalMin(value = "0.0", message = "Norma nuk mund të jetë negative")
        @DecimalMax(value = "0.999999", message = "Norma duhet të jetë nën 100%")
        BigDecimal rate,

        /** NULL = çdo lloj porosie. */
        @Size(max = 20) String appliesToType,

        Boolean isCompound,

        LocalDate validFrom
) {
    public boolean compound() {
        return Boolean.TRUE.equals(isCompound);
    }
}