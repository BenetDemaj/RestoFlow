package com.pulse.inventory.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Regjistër i pandryshueshëm. Nuk ka asnjë setter dhe asnjë metodë
 * që e modifikon — një rresht i shkruar mbetet përgjithmonë ashtu.
 * Anulimi bëhet duke shkruar një lëvizje të kundërt.
 */
@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "ingredient_id", nullable = false, updatable = false)
    private UUID ingredientId;

    @Column(name = "quantity_delta", nullable = false, updatable = false,
            precision = 14, scale = 3)
    private BigDecimal quantityDelta;

    @Column(name = "unit_cost", updatable = false, precision = 14, scale = 5)
    private BigDecimal unitCost;

    @Column(name = "movement_type", nullable = false, updatable = false, length = 20)
    private String movementType;

    @Column(name = "reference_type", updatable = false, length = 30)
    private String referenceType;

    @Column(name = "reference_id", updatable = false)
    private UUID referenceId;

    @Column(columnDefinition = "text", updatable = false)
    private String note;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected StockMovement() {
    }

    public StockMovement(Tenant tenant, UUID locationId, UUID ingredientId,
                         BigDecimal quantityDelta, MovementType type,
                         String referenceType, UUID referenceId,
                         BigDecimal unitCost, UUID createdBy) {
        this.tenant = tenant;
        this.locationId = locationId;
        this.ingredientId = ingredientId;
        this.quantityDelta = quantityDelta;
        this.movementType = type.name();
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.unitCost = unitCost;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public UUID getLocationId() { return locationId; }
    public UUID getIngredientId() { return ingredientId; }
    public BigDecimal getQuantityDelta() { return quantityDelta; }
    public String getMovementType() { return movementType; }
    public UUID getReferenceId() { return referenceId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}