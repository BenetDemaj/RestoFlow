package com.pulse.orders.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "variant_id")
    private UUID variantId;

    // SNAPSHOT — kopje, jo referencë. Nëse nesër ndryshon menuja,
    // kjo faturë mbetet ashtu siç ishte kur u shit.
    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "variant_name", length = 100)
    private String variantName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    /**
     * Kostoja për njësi — VETËM INFORMATIVE.
     * Vlera autoritative është lineCost; kjo del nga pjesëtimi i saj
     * dhe s'duhet përdorur kurrë për mbledhje totalesh.
     */
    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitCost = BigDecimal.ZERO;

    /** Kostoja e gjithë rreshtit — vlera që hyn në totalet. */
    @Column(name = "line_cost", nullable = false, precision = 14, scale = 4)
    private BigDecimal lineCost = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "cost_status", nullable = false, length = 20)
    private CostStatus costStatus = CostStatus.PENDING;

    /** Norma e kombinuar e të gjitha juridiksioneve — snapshot. */
    @Column(name = "tax_rate_total", nullable = false, precision = 9, scale = 6)
    private BigDecimal taxRateTotal = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 4)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantity = BigDecimal.ONE;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderItemStatus status = OrderItemStatus.NEW;

    @Column(columnDefinition = "text")
    private String note;

    @Column(name = "course_no")
    private Integer courseNo;

    @Column(name = "prep_station_id")
    private UUID prepStationId;

    @Column(name = "sent_at")
    private OffsetDateTime sentAt;

    @Column(name = "ready_at")
    private OffsetDateTime readyAt;

    @Column(name = "voided_at")
    private OffsetDateTime voidedAt;

    @Column(name = "voided_by")
    private UUID voidedBy;

    @Column(name = "void_reason", columnDefinition = "text")
    private String voidReason;

    @Column(name = "client_item_key", length = 80)
    private String clientItemKey;

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderItemModifier> modifiers = new ArrayList<>();

    /** Zbërthimi i taksës sipas juridiksionit — për deklaratën mujore. */
    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OrderItemTax> taxes = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected OrderItem() {
    }

    public OrderItem(Tenant tenant, Order order, UUID productId, UUID variantId,
                     String productName, String variantName,
                     BigDecimal unitPrice, BigDecimal quantity,
                     UUID prepStationId, String note, String clientItemKey) {
        this.tenant = tenant;
        this.order = order;
        this.productId = productId;
        this.variantId = variantId;
        this.productName = productName;
        this.variantName = variantName;
        this.unitPrice = unitPrice;
        this.quantity = quantity == null ? BigDecimal.ONE : quantity;
        this.prepStationId = prepStationId;
        this.note = note;
        this.clientItemKey = clientItemKey;
        this.lineTotal = BigDecimal.ZERO;
    }

    public void addModifier(OrderItemModifier modifier) {
        modifiers.add(modifier);
    }

    /**
     * Ngrin koston e rreshtit në çastin e dërgimit në kuzhinë.
     *
     * lineCost ruhet ashtu siç vjen — pa asnjë veprim që humbet
     * qindarka. unitCost llogaritet prej saj vetëm për shfaqje.
     */
    public void applyCost(LineCost cost) {
        this.lineCost = cost.amount();
        this.costStatus = cost.status();
        this.unitCost = quantity.signum() == 0
                ? BigDecimal.ZERO
                : cost.amount().divide(quantity, 4, RoundingMode.HALF_UP);
    }

    /**
     * Ngrin taksën bashkë me zbërthimin sipas juridiksionit.
     *
     * Zbërthimi ruhet sepse deklarata mujore kërkon shuma të ndara
     * për shtetin, qarkun dhe qytetin — jo totalin e mbledhur.
     */
    public void applyTax(BigDecimal rateTotal, BigDecimal amount,
                         List<OrderItemTax> breakdown) {
        this.taxRateTotal = rateTotal == null ? BigDecimal.ZERO : rateTotal;
        this.taxAmount = amount == null ? BigDecimal.ZERO : amount;
        this.taxes.clear();
        if (breakdown != null) {
            this.taxes.addAll(breakdown);
        }
    }
    /**
     * Zbritja mbi këtë rresht. Vlera negative e heq atë.
     * lineTotal rillogaritet menjëherë, që totali i porosisë të mbetet
     * i saktë pa asnjë hap shtesë.
     */
    public void applyDiscount(BigDecimal amount) {
        this.discountAmount = this.discountAmount.add(amount);
        if (this.discountAmount.signum() < 0) {
            this.discountAmount = BigDecimal.ZERO;
        }
        recalculate();
    }

    /** Çmimi i njësisë plus modifikuesit, shumëzuar me sasinë. */
    public void recalculate() {
        BigDecimal modifierTotal = BigDecimal.ZERO;
        for (OrderItemModifier m : modifiers) {
            modifierTotal = modifierTotal.add(
                    m.getPriceDelta().multiply(BigDecimal.valueOf(m.getQuantity())));
        }
        this.lineTotal = unitPrice.add(modifierTotal)
                .multiply(quantity)
                .subtract(discountAmount);
    }

    public void markSent() {
        if (status == OrderItemStatus.NEW) {
            this.status = OrderItemStatus.SENT;
            this.sentAt = OffsetDateTime.now();
        }
    }

    public void markReady() {
        this.status = OrderItemStatus.READY;
        this.readyAt = OffsetDateTime.now();
    }

    public void voidItem(UUID userId, String reason) {
        this.status = OrderItemStatus.VOID;
        this.voidedAt = OffsetDateTime.now();
        this.voidedBy = userId;
        this.voidReason = reason;
    }

    public UUID getId() { return id; }
    public Order getOrder() { return order; }
    public UUID getProductId() { return productId; }
    public UUID getVariantId() { return variantId; }
    public String getProductName() { return productName; }
    public String getVariantName() { return variantName; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getUnitCost() { return unitCost; }
    public BigDecimal getLineCost() { return lineCost; }
    public CostStatus getCostStatus() { return costStatus; }
    public BigDecimal getTaxRateTotal() { return taxRateTotal; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public OrderItemStatus getStatus() { return status; }
    public String getNote() { return note; }
    public UUID getPrepStationId() { return prepStationId; }
    public OffsetDateTime getSentAt() { return sentAt; }
    public List<OrderItemModifier> getModifiers() { return List.copyOf(modifiers); }
    public List<OrderItemTax> getTaxes() { return List.copyOf(taxes); }
}