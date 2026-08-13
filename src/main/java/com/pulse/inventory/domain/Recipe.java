package com.pulse.inventory.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Receta ka saktësisht një pronar. ID-të mbahen si UUID të thjeshtë,
 * jo si @ManyToOne — sepse pronari është nga një modul tjetër (menu),
 * dhe modulet nuk duhet të varen nga entitetet e njëri-tjetrit.
 * Kjo e mban ndarjen që do të lejojë shkëputjen e moduleve më vonë.
 */
@Entity
@Table(name = "recipes")
public class Recipe {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "product_id")
    private UUID productId;

    @Column(name = "variant_id")
    private UUID variantId;

    @Column(name = "modifier_id")
    private UUID modifierId;

    @Column(name = "prep_ingredient_id")
    private UUID prepIngredientId;

    @Column(name = "yield_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal yieldQuantity = BigDecimal.ONE;

    @Column(name = "prep_minutes")
    private Integer prepMinutes;

    @Column(name = "version_no", nullable = false)
    private int versionNo = 1;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "valid_from", nullable = false)
    private OffsetDateTime validFrom = OffsetDateTime.now();

    @Column(name = "valid_to")
    private OffsetDateTime validTo;

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<RecipeItem> items = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Recipe() {
    }

    public static Recipe forProduct(Tenant tenant, UUID productId, UUID variantId) {
        Recipe r = new Recipe();
        r.tenant = tenant;
        r.productId = productId;
        r.variantId = variantId;
        return r;
    }

    public static Recipe forModifier(Tenant tenant, UUID modifierId) {
        Recipe r = new Recipe();
        r.tenant = tenant;
        r.modifierId = modifierId;
        return r;
    }

    /** Salca që prodhohet në kuzhinë: yield = sa prodhon një grumbull. */
    public static Recipe forPrepIngredient(Tenant tenant, UUID ingredientId,
                                           BigDecimal yieldQuantity) {
        Recipe r = new Recipe();
        r.tenant = tenant;
        r.prepIngredientId = ingredientId;
        r.yieldQuantity = yieldQuantity;
        return r;
    }

    public void addItem(RecipeItem item) {
        items.add(item);
    }

    public void deactivate() {
        this.active = false;
        this.validTo = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getProductId() { return productId; }
    public UUID getVariantId() { return variantId; }
    public UUID getModifierId() { return modifierId; }
    public UUID getPrepIngredientId() { return prepIngredientId; }
    public BigDecimal getYieldQuantity() { return yieldQuantity; }
    public boolean isActive() { return active; }
    public List<RecipeItem> getItems() { return List.copyOf(items); }
}