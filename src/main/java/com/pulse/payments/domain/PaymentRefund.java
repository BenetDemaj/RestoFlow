package com.pulse.payments.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Kthimi është rresht i ri, jo modifikim i pagesës.
 * I njëjti parim si stock_movements: e kaluara nuk rishkruhet.
 */
@Entity
@Table(name = "payment_refunds")
public class PaymentRefund {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(columnDefinition = "text", updatable = false)
    private String reason;

    @Column(name = "provider_txn_id", length = 120, updatable = false)
    private String providerTxnId;

    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected PaymentRefund() {
    }

    public PaymentRefund(Tenant tenant, UUID paymentId, BigDecimal amount,
                         String reason, UUID createdBy) {
        this.tenant = tenant;
        this.paymentId = paymentId;
        this.amount = amount;
        this.reason = reason;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public BigDecimal getAmount() { return amount; }
    public String getReason() { return reason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}