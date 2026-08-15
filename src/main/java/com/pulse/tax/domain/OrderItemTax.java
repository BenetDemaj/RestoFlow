package com.pulse.orders.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Taksa e një juridiksioni mbi një rresht porosie, e ngrirë përgjithmonë.
 *
 * Normat ruhen si snapshot: nëse qyteti e ngre taksën nesër, kjo faturë
 * mbetet e pandryshuar — dhe deklarata e muajit të kaluar mbetet e saktë.
 */
@Entity
@Table(name = "order_item_taxes")
public class OrderItemTax {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @Column(name = "tax_rate_id")
    private UUID taxRateId;

    @Column(name = "jurisdiction_level", nullable = false, length = 20)
    private String jurisdictionLevel;

    @Column(name = "jurisdiction_name", nullable = false, length = 120)
    private String jurisdictionName;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal rate;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal amount;

    protected OrderItemTax() {
    }

    public OrderItemTax(Tenant tenant, OrderItem orderItem, UUID taxRateId,
                        String jurisdictionLevel, String jurisdictionName,
                        BigDecimal rate, BigDecimal amount) {
        this.tenant = tenant;
        this.orderItem = orderItem;
        this.taxRateId = taxRateId;
        this.jurisdictionLevel = jurisdictionLevel;
        this.jurisdictionName = jurisdictionName;
        this.rate = rate;
        this.amount = amount;
    }

    public UUID getId() { return id; }
    public UUID getTaxRateId() { return taxRateId; }
    public String getJurisdictionLevel() { return jurisdictionLevel; }
    public String getJurisdictionName() { return jurisdictionName; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getAmount() { return amount; }
}