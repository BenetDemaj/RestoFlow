package com.pulse.menu.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(name = "product_modifier_groups")
public class ProductModifierGroup {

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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modifier_group_id", nullable = false)
    private ModifierGroup modifierGroup;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ProductModifierGroup() {
    }

    public ProductModifierGroup(Tenant tenant, Product product,
                                ModifierGroup modifierGroup, int sortOrder) {
        this.tenant = tenant;
        this.product = product;
        this.modifierGroup = modifierGroup;
        this.sortOrder = sortOrder;
    }

    public UUID getId() { return id; }
    public Product getProduct() { return product; }
    public ModifierGroup getModifierGroup() { return modifierGroup; }
    public int getSortOrder() { return sortOrder; }
}