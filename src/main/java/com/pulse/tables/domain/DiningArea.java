package com.pulse.tables.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

/**
 * Një zonë e sallës: brenda, terrasa, bari, kati i dytë.
 *
 * Ekziston sepse monitori i sallës s'mund të shfaqë pesëdhjetë tavolina
 * në një listë të vetme — kamarieri kërkon sipas zonës ku ndodhet.
 */
@Entity
@Table(name = "dining_areas")
public class DiningArea {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected DiningArea() {
    }

    public DiningArea(Tenant tenant, UUID locationId, String name, int sortOrder) {
        this.tenant = tenant;
        this.locationId = locationId;
        this.name = name;
        this.sortOrder = sortOrder;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getLocationId() { return locationId; }
    public String getName() { return name; }
    public int getSortOrder() { return sortOrder; }
}