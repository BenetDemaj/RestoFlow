package com.pulse.payments.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Sesioni i arkës për një ndërrim.
 *
 * Në fillim futet floti (paratë e imëta për kusur), në fund numërohet
 * sirtari. Diferenca mes asaj që pret sistemi dhe asaj që gjendet
 * është treguesi kryesor i humbjeve — prandaj ruhet gjithmonë, edhe
 * kur është zero.
 */
@Entity
@Table(name = "cash_sessions")
public class CashSession {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "opened_by", nullable = false)
    private UUID openedBy;

    @Column(name = "opened_at", nullable = false)
    private OffsetDateTime openedAt = OffsetDateTime.now();

    @Column(name = "opening_float", nullable = false, precision = 12, scale = 2)
    private BigDecimal openingFloat = BigDecimal.ZERO;

    @Column(name = "closed_by")
    private UUID closedBy;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "expected_amount", precision = 12, scale = 2)
    private BigDecimal expectedAmount;

    @Column(name = "counted_amount", precision = 12, scale = 2)
    private BigDecimal countedAmount;

    @Column(precision = 12, scale = 2)
    private BigDecimal variance;

    @Column(columnDefinition = "text")
    private String note;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected CashSession() {
    }

    public CashSession(Tenant tenant, UUID locationId, UUID openedBy,
                       BigDecimal openingFloat) {
        this.tenant = tenant;
        this.locationId = locationId;
        this.openedBy = openedBy;
        this.openingFloat = openingFloat == null ? BigDecimal.ZERO : openingFloat;
    }

    /**
     * Mbyllja: sistemi thotë sa duhet, arkëtari numëron sa ka.
     * Diferenca llogaritet këtu dhe nuk ndryshohet kurrë më pas.
     */
    public void close(UUID closedBy, BigDecimal expected, BigDecimal counted, String note) {
        this.closedBy = closedBy;
        this.closedAt = OffsetDateTime.now();
        this.expectedAmount = expected;
        this.countedAmount = counted;
        this.variance = counted == null || expected == null
                ? null
                : counted.subtract(expected);
        this.note = note;
        this.status = "CLOSED";
    }

    public boolean isOpen() {
        return "OPEN".equals(status);
    }

    public UUID getId() { return id; }
    public UUID getLocationId() { return locationId; }
    public UUID getOpenedBy() { return openedBy; }
    public OffsetDateTime getOpenedAt() { return openedAt; }
    public BigDecimal getOpeningFloat() { return openingFloat; }
    public UUID getClosedBy() { return closedBy; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public BigDecimal getExpectedAmount() { return expectedAmount; }
    public BigDecimal getCountedAmount() { return countedAmount; }
    public BigDecimal getVariance() { return variance; }
    public String getNote() { return note; }
    public String getStatus() { return status; }
}