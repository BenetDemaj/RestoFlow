package com.pulse.payments.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "cash_session_id")
    private UUID cashSessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    /** Shuma që mbulon faturën. Bakshishi është veç. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "tip_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal tipAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.CAPTURED;

    @Column(length = 40)
    private String provider;

    @Column(name = "provider_txn_id", length = 120)
    private String providerTxnId;

    @Column(name = "card_last4", length = 4)
    private String cardLast4;

    @Column(name = "card_brand", length = 20)
    private String cardBrand;

    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;

    @Column(name = "processed_by")
    private UUID processedBy;

    @Column(columnDefinition = "text")
    private String note;

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Payment() {
    }

    public Payment(Tenant tenant, UUID locationId, UUID orderId, PaymentMethod method,
                   BigDecimal amount, BigDecimal tipAmount, UUID processedBy) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Shuma duhet të jetë pozitive");
        }
        this.tenant = tenant;
        this.locationId = locationId;
        this.orderId = orderId;
        this.method = method;
        this.amount = amount;
        this.tipAmount = tipAmount == null ? BigDecimal.ZERO : tipAmount;
        this.processedBy = processedBy;
    }

    public void attachToSession(UUID cashSessionId) {
        this.cashSessionId = cashSessionId;
    }

    /** Të dhënat e kartës që lejohet të ruhen — asgjë më shumë. */
    public void recordCard(String provider, String txnId, String last4, String brand) {
        this.provider = provider;
        this.providerTxnId = txnId;
        this.cardLast4 = last4;
        this.cardBrand = brand;
    }

    public void setIdempotencyKey(String key) {
        this.idempotencyKey = key;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public void markRefunded() {
        this.status = PaymentStatus.REFUNDED;
    }

    public void voidPayment() {
        this.status = PaymentStatus.VOIDED;
    }

    public boolean isCaptured() {
        return status == PaymentStatus.CAPTURED;
    }

    public UUID getId() { return id; }
    public UUID getLocationId() { return locationId; }
    public UUID getOrderId() { return orderId; }
    public UUID getCashSessionId() { return cashSessionId; }
    public PaymentMethod getMethod() { return method; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getTipAmount() { return tipAmount; }
    public PaymentStatus getStatus() { return status; }
    public String getProvider() { return provider; }
    public String getProviderTxnId() { return providerTxnId; }
    public String getCardLast4() { return cardLast4; }
    public String getCardBrand() { return cardBrand; }
    public UUID getProcessedBy() { return processedBy; }
    public String getNote() { return note; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}