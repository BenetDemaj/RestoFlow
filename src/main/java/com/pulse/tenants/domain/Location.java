package com.pulse.tenants.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Entity
@Table(name = "locations")
public class Location {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    // LAZY me qëllim: pa këtë, çdo lexim lokacioni sjell edhe tenantin
    // me një query të dytë — problemi klasik N+1.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 200)
    private String name;

    @Embedded
    private Address address;

    @Column(nullable = false, length = 64)
    private String timezone = "America/New_York";

    @Column(name = "business_day_start", nullable = false)
    private LocalTime businessDayStart = LocalTime.of(4, 0);

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Location() {
        // e kërkon JPA
    }

    public Location(Tenant tenant, String name, Address address,
                    String timezone, LocalTime businessDayStart) {
        this.tenant = tenant;
        this.name = name;
        this.address = address;
        applyTimezone(timezone);
        if (businessDayStart != null) {
            this.businessDayStart = businessDayStart;
        }
    }

    /**
     * Dështon këtu, jo më vonë. Një timezone i gabuar do të prishte
     * llogaritjen e ditës së punës dhe të gjitha raportet ditore —
     * dhe gabimi do të dukej krejt i palidhur me shkakun.
     */
    private void applyTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return;   // mbetet parazgjedhja
        }
        if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
            throw new DateTimeException("Timezone i panjohur: " + timezone);
        }
        this.timezone = timezone;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getName() { return name; }
    public Address getAddress() { return address; }
    public String getTimezone() { return timezone; }
    public LocalTime getBusinessDayStart() { return businessDayStart; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}