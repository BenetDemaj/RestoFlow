package com.pulse.menu.api;

import com.pulse.menu.domain.Product;
import com.pulse.menu.domain.ProductVariant;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        String description,
        String sku,
        BigDecimal basePrice,
        UUID categoryId,
        String categoryName,
        UUID prepStationId,
        String imageUrl,
        int sortOrder,
        boolean active,
        boolean stockItem,
        List<VariantResponse> variants,
        List<UUID> modifierGroupIds
) {
    public record VariantResponse(
            UUID id, String name, BigDecimal priceDelta,
            BigDecimal finalPrice, boolean isDefault, int sortOrder
    ) {
        static VariantResponse from(Product p, ProductVariant v) {
            return new VariantResponse(v.getId(), v.getName(), v.getPriceDelta(),
                    p.priceFor(v), v.isDefaultVariant(), v.getSortOrder());
        }
    }

    public static ProductResponse from(Product p, List<UUID> modifierGroupIds) {
        return new ProductResponse(
                p.getId(), p.getName(), p.getDescription(), p.getSku(),
                p.getBasePrice(),
                p.getCategory() == null ? null : p.getCategory().getId(),
                p.getCategory() == null ? null : p.getCategory().getName(),
                p.getPrepStationId(), p.getImageUrl(), p.getSortOrder(),
                p.isActive(), p.isStockItem(),
                p.getVariants().stream()
                        .filter(ProductVariant::isActive)
                        .map(v -> VariantResponse.from(p, v))
                        .toList(),
                modifierGroupIds
        );
    }
}