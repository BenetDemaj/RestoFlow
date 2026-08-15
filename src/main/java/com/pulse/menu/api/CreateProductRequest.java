package com.pulse.menu.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Rregull i përgjithshëm për DTO-t e kërkesave: fushat opsionale kurrë
 * primitive. Boolean, Integer, Long — jo boolean, int, long. Primitivi
 * dështon te deserializimi kur klienti nuk e dërgon fushën, dhe gabimi
 * del si 400 pa asnjë tregues se cila fushë e shkaktoi.
 */
public record CreateProductRequest(

        @NotBlank(message = "Emri është i detyrueshëm")
        @Size(max = 200)
        String name,

        @Size(max = 2000) String description,
        @Size(max = 60)   String sku,

        @NotNull(message = "Çmimi është i detyrueshëm")
        @DecimalMin(value = "0.00", message = "Çmimi nuk mund të jetë negativ")
        BigDecimal basePrice,

        UUID categoryId,
        UUID prepStationId,

        /** NULL = merret grupi i parazgjedhur i tenantit gjatë porosisë. */
        UUID taxGroupId,

        String imageUrl,
        Integer sortOrder,

        @Valid List<VariantRequest> variants
) {
    public int order() {
        return sortOrder == null ? 0 : sortOrder;
    }

    public record VariantRequest(

            @NotBlank @Size(max = 100)
            String name,

            BigDecimal priceDelta,
            Boolean isDefault,
            Integer sortOrder
    ) {
        public int order() {
            return sortOrder == null ? 0 : sortOrder;
        }

        public boolean asDefault() {
            return Boolean.TRUE.equals(isDefault);
        }
    }
}