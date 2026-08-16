package com.pulse.tables.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "dining_tables")
public class DiningTable {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "area_id")
    private UUID areaId;

    @Column(nullable = false, length = 20)
    private String label;

    private Integer seats;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TableStatus status = TableStatus.FREE;

    /**
     * Kur ky grup zë disa tavolina, të tjerat tregojnë te kryesorja.
     * Fatura mbahet vetëm te ajo — të tjerat janë të zëna por pa porosi.
     */
    @Column(name = "merged_into_id")
    private UUID mergedIntoId;

    @Column(name = "assigned_waiter_id")
    private UUID assignedWaiterId;

    /** Prej kur rri kjo tavolinë — treguesi i qarkullimit. */
    @Column(name = "occupied_at")
    private OffsetDateTime occupiedAt;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private int version;

    protected DiningTable() {
    }

    public DiningTable(Tenant tenant, UUID locationId, UUID areaId,
                       String label, Integer seats) {
        this.tenant = tenant;
        this.locationId = locationId;
        this.areaId = areaId;
        this.label = label;
        this.seats = seats;
    }

    /**
     * Klientët u ulën. Ora nis tani — dhe nuk rinisit nëse thirret
     * sërish, që një porosi e dytë të mos e fshijë kohën e pritjes.
     */
    public void occupy(UUID waiterId) {
        if (status != TableStatus.OCCUPIED) {
            this.occupiedAt = OffsetDateTime.now();
        }
        this.status = TableStatus.OCCUPIED;
        if (waiterId != null) {
            this.assignedWaiterId = waiterId;
        }
    }

    /**
     * Fatura u mbyll. Tavolina bëhet DIRTY, jo FREE — dikush duhet ta
     * pastrojë, dhe pa këtë hap monitori do ta tregonte si gati
     * ndërsa mbi të ka ende pjata.
     */
    public void release() {
        this.status = TableStatus.DIRTY;
        this.occupiedAt = null;
        this.mergedIntoId = null;
    }

    public void markClean() {
        this.status = TableStatus.FREE;
        this.assignedWaiterId = null;
    }

    public void reserve() {
        if (status == TableStatus.OCCUPIED) {
            throw new IllegalStateException("Tavolina është e zënë");
        }
        this.status = TableStatus.RESERVED;
    }

    /** Bashkohet me një tavolinë kryesore për një grup të madh. */
    public void mergeInto(DiningTable primary) {
        if (primary.getId().equals(this.id)) {
            throw new IllegalArgumentException("Tavolina s'bashkohet me vetveten");
        }
        if (primary.getMergedIntoId() != null) {
            // Pa këtë, një zinxhir A→B→C do ta bënte të pamundur
            // gjetjen e faturës nga cilado tavolinë.
            throw new IllegalArgumentException(
                    "Tavolina kryesore është vetë e bashkuar diku tjetër");
        }
        this.mergedIntoId = primary.getId();
        this.status = TableStatus.OCCUPIED;
        if (this.occupiedAt == null) {
            this.occupiedAt = OffsetDateTime.now();
        }
    }

    public void unmerge() {
        this.mergedIntoId = null;
    }

    public void assignWaiter(UUID waiterId) {
        this.assignedWaiterId = waiterId;
    }

    public void deactivate() {
        this.active = false;
    }

    /** Sa minuta rri ky grup — shifra që tregon qarkullimin. */
    public long minutesOccupied() {
        return occupiedAt == null
                ? 0
                : Duration.between(occupiedAt, OffsetDateTime.now()).toMinutes();
    }

    public boolean isMerged() { return mergedIntoId != null; }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getLocationId() { return locationId; }
    public UUID getAreaId() { return areaId; }
    public String getLabel() { return label; }
    public Integer getSeats() { return seats; }
    public TableStatus getStatus() { return status; }
    public UUID getMergedIntoId() { return mergedIntoId; }
    public UUID getAssignedWaiterId() { return assignedWaiterId; }
    public OffsetDateTime getOccupiedAt() { return occupiedAt; }
    public boolean isActive() { return active; }
}