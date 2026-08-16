package com.pulse.discounts.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Një lloj zbritjeje i lejuar, i përcaktuar nga pronari.
 *
 * Ekzistenca e listës është vetë një kontroll: kamarieri zgjedh nga
 * ajo që lejohet, në vend që të shkruajë çfarëdo shume. Zbritjet
 * manuale mbeten të mundura, por kërkojnë rol menaxherial.
 */
@Entity
@Table(name = "discounts")
public class Discount {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private DiscountType discountType;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal value;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DiscountScope scope = DiscountScope.ORDER;

    @Column(name = "requires_approval", nullable = false)
    private boolean requiresApproval;

    @Column(name = "requires_reason", nullable = false)
    private boolean requiresReason;

    @Column(name = "max_amount", precision = 12, scale = 2)
    private BigDecimal maxAmount;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Discount() {
    }

    public Discount(Tenant tenant, String name, DiscountType type,
                    BigDecimal value, DiscountScope scope) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException("Vlera duhet të jetë pozitive");
        }
        if (type == DiscountType.PERCENT && value.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(
                    "Përqindja shprehet si raport: 0.10 për 10%, jo 10");
        }
        this.tenant = tenant;
        this.name = name;
        this.discountType = type;
        this.value = value;
        this.scope = scope == null ? DiscountScope.ORDER : scope;
    }

    public void setControls(boolean requiresApproval, boolean requiresReason,
                            BigDecimal maxAmount) {
        this.requiresApproval = requiresApproval;
        this.requiresReason = requiresReason;
        this.maxAmount = maxAmount;
    }

    public void deactivate() {
        this.active = false;
    }

    /**
     * Sa zbritet realisht mbi një bazë të dhënë.
     *
     * Tavani zbatohet këtu: një zbritje 50% mbi një faturë prej 400
     * do të ishte 200, por nëse maxAmount është 50, zbriten 50.
     * Kjo e mbron restorantin nga zbatimi i një lloji të menduar për
     * fatura të vogla mbi një faturë të madhe.
     */
    public BigDecimal amountFor(BigDecimal base) {
        BigDecimal amount = discountType == DiscountType.PERCENT
                ? base.multiply(value)
                : value;

        if (maxAmount != null && amount.compareTo(maxAmount) > 0) {
            amount = maxAmount;
        }
        // Kurrë më shumë se vetë baza — përndryshe totali bëhet negativ.
        if (amount.compareTo(base) > 0) {
            amount = base;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public String getName() { return name; }
    public DiscountType getDiscountType() { return discountType; }
    public BigDecimal getValue() { return value; }
    public DiscountScope getScope() { return scope; }
    public boolean isRequiresApproval() { return requiresApproval; }
    public boolean isRequiresReason() { return requiresReason; }
    public BigDecimal getMaxAmount() { return maxAmount; }
    public boolean isActive() { return active; }
}