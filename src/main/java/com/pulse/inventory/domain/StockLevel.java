package com.pulse.inventory.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "stock_levels")
@IdClass(StockLevelId.class)
public class StockLevel {

    @Id
    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Id
    @Column(name = "ingredient_id", nullable = false)
    private UUID ingredientId;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity = BigDecimal.ZERO;

    @Column(name = "avg_unit_cost", nullable = false, precision = 14, scale = 5)
    private BigDecimal avgUnitCost = BigDecimal.ZERO;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected StockLevel() {
    }

    public StockLevel(UUID tenantId, UUID locationId, UUID ingredientId) {
        this.tenantId = tenantId;
        this.locationId = locationId;
        this.ingredientId = ingredientId;
    }

    public UUID getLocationId() { return locationId; }
    public UUID getIngredientId() { return ingredientId; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getAvgUnitCost() { return avgUnitCost; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}