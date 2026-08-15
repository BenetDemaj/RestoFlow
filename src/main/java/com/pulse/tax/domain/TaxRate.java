package com.pulse.tax.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Një normë e vetme, e një juridiksioni të vetëm.
 *
 * Norma përfundimtare e një produkti është shuma e disa rreshtave të
 * tillë: shteti 6.25% plus qarku 0.5% plus qyteti 1% plus distrikti
 * i transportit 1% — dhe secili duhet të deklarohet veçmas te
 * autoriteti përkatës, jo si total.
 */
@Entity
@Table(name = "tax_rates")
public class TaxRate {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "tax_group_id", nullable = false)
    private UUID taxGroupId;

    /** NULL = vlen për të gjitha lokacionet e tenantit. */
    @Column(name = "location_id")
    private UUID locationId;

    @Column(name = "jurisdiction_level", nullable = false, length = 20)
    private String jurisdictionLevel;

    @Column(name = "jurisdiction_name", nullable = false, length = 120)
    private String jurisdictionName;

    /** 0.062500 = 6.25%. Gjashtë shifra sepse disa distrikte
     *  kanë norma si 0.001750. */
    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal rate;

    /** NULL = çdo lloj porosie. Disa shtete taksojnë ndryshe
     *  ushqimin për këtu nga atë me vete. */
    @Column(name = "applies_to_type", length = 20)
    private String appliesToType;

    /** Taksë mbi taksë: baza përfshin tashmë taksat e thjeshta. */
    @Column(name = "is_compound", nullable = false)
    private boolean compound;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom = LocalDate.now();

    @Column(name = "valid_to")
    private LocalDate validTo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected TaxRate() {
    }

    public TaxRate(Tenant tenant, UUID taxGroupId, UUID locationId,
                   String jurisdictionLevel, String jurisdictionName,
                   BigDecimal rate, String appliesToType, boolean compound,
                   LocalDate validFrom) {
        this.tenant = tenant;
        this.taxGroupId = taxGroupId;
        this.locationId = locationId;
        this.jurisdictionLevel = jurisdictionLevel;
        this.jurisdictionName = jurisdictionName;
        this.rate = rate;
        this.appliesToType = appliesToType;
        this.compound = compound;
        if (validFrom != null) {
            this.validFrom = validFrom;
        }
    }

    /**
     * A vlen kjo normë për këtë lokacion, lloj porosie dhe datë?
     *
     * Filtrimi bëhet këtu, në memorie, sepse normat ngarkohen të gjitha
     * me një query — një restorant ka 10-30 gjithsej, dhe kërkimi për
     * çdo rresht porosie do të prodhonte dhjetëra query pa nevojë.
     */
    public boolean appliesTo(UUID locationId, String orderType, LocalDate on) {
        if (this.locationId != null && !this.locationId.equals(locationId)) {
            return false;
        }
        if (this.appliesToType != null && !this.appliesToType.equals(orderType)) {
            return false;
        }
        if (validFrom.isAfter(on)) {
            return false;
        }
        return validTo == null || !validTo.isBefore(on);
    }

    /**
     * Norma nuk fshihet — i vendoset data e skadimit.
     * Faturat e vjetra e ruajnë normën si snapshot, por historiku i
     * konfigurimit duhet të mbetet i lexueshëm.
     */
    public void expire(LocalDate on) {
        this.validTo = on;
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getTaxGroupId() { return taxGroupId; }
    public UUID getLocationId() { return locationId; }
    public String getJurisdictionLevel() { return jurisdictionLevel; }
    public String getJurisdictionName() { return jurisdictionName; }
    public BigDecimal getRate() { return rate; }
    public String getAppliesToType() { return appliesToType; }
    public boolean isCompound() { return compound; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}