package com.pulse.orders.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_item_modifiers")
public class OrderItemModifier {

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

    @Column(name = "modifier_id", nullable = false)
    private UUID modifierId;

    @Column(name = "modifier_name", nullable = false, length = 120)
    private String modifierName;      // SNAPSHOT

    @Column(name = "price_delta", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceDelta = BigDecimal.ZERO;

    @Column(nullable = false)
    private int quantity = 1;

    protected OrderItemModifier() {
    }

    public OrderItemModifier(Tenant tenant, OrderItem orderItem, UUID modifierId,
                             String modifierName, BigDecimal priceDelta, int quantity) {
        this.tenant = tenant;
        this.orderItem = orderItem;
        this.modifierId = modifierId;
        this.modifierName = modifierName;
        this.priceDelta = priceDelta == null ? BigDecimal.ZERO : priceDelta;
        this.quantity = quantity <= 0 ? 1 : quantity;
    }

    public UUID getId() { return id; }
    public UUID getModifierId() { return modifierId; }
    public String getModifierName() { return modifierName; }
    public BigDecimal getPriceDelta() { return priceDelta; }
    public int getQuantity() { return quantity; }
}