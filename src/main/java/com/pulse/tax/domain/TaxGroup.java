package com.pulse.tax.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Klasifikimi tatimor i një produkti.
 *
 * Kodet tipike në SHBA: PREPARED_FOOD, GROCERY, ALCOHOL, NON_FOOD.
 * Pica e nxehtë dhe qesja e miellit shiten nga i njëjti lokal, por
 * taksohen krejt ndryshe — prandaj grupi, jo norma, i takon produktit.
 */
@Entity
@Table(name = "tax_groups")
public class TaxGroup {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "is_default", nullable = false)
    private boolean defaultGroup;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected TaxGroup() {
    }

    public TaxGroup(Tenant tenant, String code, String name, boolean defaultGroup) {
        this.tenant = tenant;
        this.code = code;
        this.name = name;
        this.defaultGroup = defaultGroup;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public boolean isDefaultGroup() { return defaultGroup; }
}