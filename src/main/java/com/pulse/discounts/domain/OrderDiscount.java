package com.pulse.discounts.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Një zbritje e zbatuar mbi një porosi, e ngrirë përgjithmonë.
 *
 * Rreshti është i pandryshueshëm: asnjë setter, asnjë metodë që e
 * modifikon. Heqja e një zbritjeje bëhet duke fshirë rreshtin brenda
 * së njëjtës porosi të hapur — pas mbylljes, gjurma mbetet.
 *
 * appliedBy është NOT NULL me qëllim: një zbritje pa autor është
 * pikërisht ajo që ky modul synon ta bëjë të pamundur.
 */
@Entity
@Table(name = "order_discounts")
public class OrderDiscount {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_item_id", updatable = false)
    private UUID orderItemId;

    @Column(name = "discount_id", updatable = false)
    private UUID discountId;

    // SNAPSHOT — nëse pronari e ndryshon llojin nesër, kjo faturë
    // mbetet e lexueshme dhe e auditueshme ashtu siç ishte.
    @Column(name = "name_snapshot", nullable = false, updatable = false, length = 120)
    private String nameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, updatable = false, length = 20)
    private DiscountType discountType;

    @Column(nullable = false, updatable = false, precision = 12, scale = 4)
    private BigDecimal value;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(columnDefinition = "text", updatable = false)
    private String reason;

    @Column(name = "applied_by", nullable = false, updatable = false)
    private UUID appliedBy;

    @Column(name = "approved_by", updatable = false)
    private UUID approvedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected OrderDiscount() {
    }

    public OrderDiscount(Tenant tenant, UUID orderId, UUID orderItemId,
                         Discount source, String nameSnapshot,
                         DiscountType type, BigDecimal value, BigDecimal amount,
                         String reason, UUID appliedBy, UUID approvedBy) {
        this.tenant = tenant;
        this.orderId = orderId;
        this.orderItemId = orderItemId;
        this.discountId = source == null ? null : source.getId();
        this.nameSnapshot = nameSnapshot;
        this.discountType = type;
        this.value = value;
        this.amount = amount;
        this.reason = reason;
        this.appliedBy = appliedBy;
        this.approvedBy = approvedBy;
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getOrderItemId() { return orderItemId; }
    public UUID getDiscountId() { return discountId; }
    public String getNameSnapshot() { return nameSnapshot; }
    public DiscountType getDiscountType() { return discountType; }
    public BigDecimal getValue() { return value; }
    public BigDecimal getAmount() { return amount; }
    public String getReason() { return reason; }
    public UUID getAppliedBy() { return appliedBy; }
    public UUID getApprovedBy() { return approvedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}