package com.pulse.menu.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    /**
     * Klasifikimi tatimor. NULL = merret grupi i parazgjedhur i tenantit.
     *
     * Grupi, jo norma: pica e nxehtë dhe qesja e miellit shiten nga i
     * njëjti lokal por taksohen krejt ndryshe, dhe normat ndryshojnë
     * sipas juridiksionit — prandaj produkti mban vetëm klasifikimin.
     */
    @Column(name = "tax_group_id")
    private UUID taxGroupId;

    @Column(name = "prep_station_id")
    private UUID prepStationId;

    @Column(length = 60)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    // NUMERIC → BigDecimal. Kurrë double.
    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Column(name = "is_stock_item", nullable = false)
    private boolean stockItem;

    @Column(name = "stock_ingredient_id")
    private UUID stockIngredientId;

    @Column(name = "image_url", columnDefinition = "text")
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /**
     * Variantet i takojnë produktit dhe nuk jetojnë pa të —
     * prandaj cascade dhe orphanRemoval. LAZY sepse lista e menusë
     * nuk i do gjithmonë.
     */
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("sortOrder ASC")
    private List<ProductVariant> variants = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Product() {
    }

    public Product(Tenant tenant, String name, BigDecimal basePrice) {
        this.tenant = tenant;
        this.name = name;
        this.basePrice = basePrice;
    }

    public void assignCategory(Category category) { this.category = category; }
    public void assignPrepStation(UUID prepStationId) { this.prepStationId = prepStationId; }
    public void assignTaxGroup(UUID taxGroupId) { this.taxGroupId = taxGroupId; }
    public void changePrice(BigDecimal basePrice) { this.basePrice = basePrice; }
    public void deactivate() { this.active = false; }

    public void describe(String description, String sku, String imageUrl, int sortOrder) {
        this.description = description;
        this.sku = (sku == null || sku.isBlank()) ? null : sku;
        this.imageUrl = imageUrl;
        this.sortOrder = sortOrder;
    }

    /** Për produktet që shiten direkt nga stoku, si kola në shishe. */
    public void linkToStock(UUID ingredientId) {
        this.stockItem = true;
        this.stockIngredientId = ingredientId;
    }

    public void addVariant(ProductVariant variant) {
        variants.add(variant);
    }

    /** Çmimi përfundimtar i një varianti: bazë + delta. */
    public BigDecimal priceFor(ProductVariant variant) {
        return variant == null ? basePrice : basePrice.add(variant.getPriceDelta());
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public Category getCategory() { return category; }
    public UUID getTaxGroupId() { return taxGroupId; }
    public UUID getPrepStationId() { return prepStationId; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getBasePrice() { return basePrice; }
    public boolean isStockItem() { return stockItem; }
    public UUID getStockIngredientId() { return stockIngredientId; }
    public String getImageUrl() { return imageUrl; }
    public int getSortOrder() { return sortOrder; }
    public boolean isActive() { return active; }
    public List<ProductVariant> getVariants() { return List.copyOf(variants); }
}