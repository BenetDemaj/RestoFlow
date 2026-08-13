package com.pulse.menu.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "modifier_groups")
public class ModifierGroup {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "min_select", nullable = false)
    private int minSelect;

    @Column(name = "max_select")
    private Integer maxSelect;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("sortOrder ASC")
    private List<Modifier> modifiers = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    protected ModifierGroup() {
    }

    public ModifierGroup(Tenant tenant, String name, int minSelect,
                         Integer maxSelect, int sortOrder) {
        this.tenant = tenant;
        this.name = name;
        this.minSelect = minSelect;
        this.maxSelect = maxSelect;
        this.sortOrder = sortOrder;
    }

    public void addModifier(Modifier modifier) {
        modifiers.add(modifier);
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getName() { return name; }
    public int getMinSelect() { return minSelect; }
    public Integer getMaxSelect() { return maxSelect; }
    public int getSortOrder() { return sortOrder; }
    public boolean isActive() { return active; }
    public List<Modifier> getModifiers() { return List.copyOf(modifiers); }
}