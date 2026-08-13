package com.pulse.inventory.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "ingredients")
public class Ingredient {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "base_unit", nullable = false, length = 10)
    private String baseUnit;

    @Column(length = 80)
    private String category;

    @Column(name = "is_prep_item", nullable = false)
    private boolean prepItem;

    @Column(name = "track_batches", nullable = false)
    private boolean trackBatches;

    @Column(name = "low_stock_threshold", precision = 14, scale = 3)
    private BigDecimal lowStockThreshold;

    @Column(name = "shelf_life_days")
    private Integer shelfLifeDays;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Ingredient() {
    }

    public Ingredient(Tenant tenant, String name, String baseUnit) {
        this.tenant = tenant;
        this.name = name;
        this.baseUnit = validateUnit(baseUnit);
    }

    private static String validateUnit(String unit) {
        if (!"g".equals(unit) && !"ml".equals(unit) && !"pc".equals(unit)) {
            throw new IllegalArgumentException(
                    "Njësia bazë duhet të jetë g, ml ose pc — jo: " + unit);
        }
        return unit;
    }

    public void describe(String category, BigDecimal lowStockThreshold,
                         Integer shelfLifeDays) {
        this.category = category;
        this.lowStockThreshold = lowStockThreshold;
        this.shelfLifeDays = shelfLifeDays;
    }

    public void markAsPrepItem() { this.prepItem = true; }
    public void enableBatchTracking() { this.trackBatches = true; }
    public void deactivate() { this.active = false; }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getName() { return name; }
    public String getBaseUnit() { return baseUnit; }
    public String getCategory() { return category; }
    public boolean isPrepItem() { return prepItem; }
    public boolean isTrackBatches() { return trackBatches; }
    public BigDecimal getLowStockThreshold() { return lowStockThreshold; }
    public Integer getShelfLifeDays() { return shelfLifeDays; }
    public boolean isActive() { return active; }
}