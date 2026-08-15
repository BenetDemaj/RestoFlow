package com.pulse.suppliers.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record MatchLineRequest(

        @NotNull UUID ingredientId,

        /** Sasia në njësi bazë — gram, jo paketa. */
        @NotNull @Positive BigDecimal baseQuantity,

        /** Nëse TRUE, sistemi e mëson këtë përputhje për herën tjetër. */
        Boolean createMapping
) {
    public boolean shouldCreateMapping() {
        return Boolean.TRUE.equals(createMapping);
    }
}