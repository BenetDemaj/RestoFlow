package com.pulse.menu.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "price_delta", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceDelta = BigDecimal.ZERO;

    @Column(name = "is_default", nullable = false)
    private boolean defaultVariant;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private int version;

    protected ProductVariant() {
    }

    public ProductVariant(Tenant tenant, Product product, String name,
                          BigDecimal priceDelta, boolean defaultVariant, int sortOrder) {
        this.tenant = tenant;
        this.product = product;
        this.name = name;
        this.priceDelta = priceDelta == null ? BigDecimal.ZERO : priceDelta;
        this.defaultVariant = defaultVariant;
        this.sortOrder = sortOrder;
    }

    public UUID getId() { return id; }
    public Product getProduct() { return product; }
    public String getName() { return name; }
    public BigDecimal getPriceDelta() { return priceDelta; }
    public boolean isDefaultVariant() { return defaultVariant; }
    public int getSortOrder() { return sortOrder; }
    public boolean isActive() { return active; }
}