package com.pulse.menu.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "modifiers")
public class Modifier {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "modifier_group_id", nullable = false)
    private ModifierGroup group;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "price_delta", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceDelta = BigDecimal.ZERO;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private int version;

    protected Modifier() {
    }

    public Modifier(Tenant tenant, ModifierGroup group, String name,
                    BigDecimal priceDelta, int sortOrder) {
        this.tenant = tenant;
        this.group = group;
        this.name = name;
        this.priceDelta = priceDelta == null ? BigDecimal.ZERO : priceDelta;
        this.sortOrder = sortOrder;
    }

    public UUID getId() { return id; }
    public ModifierGroup getGroup() { return group; }
    public String getName() { return name; }
    public BigDecimal getPriceDelta() { return priceDelta; }
    public int getSortOrder() { return sortOrder; }
    public boolean isActive() { return active; }
}