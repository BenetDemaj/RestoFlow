package com.pulse.suppliers.domain;

import com.pulse.inventory.domain.Ingredient;
import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "purchase_invoice_items")
public class PurchaseInvoiceItem {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private PurchaseInvoice invoice;

    @Column(name = "line_no", nullable = false)
    private int lineNo;

    /** Teksti origjinal i faturës — ruhet gjithmonë, edhe pas përputhjes. */
    @Column(name = "line_text", length = 300)
    private String lineText;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ingredient_id")
    private Ingredient ingredient;

    @Column(name = "mapping_id")
    private UUID mappingId;

    @Column(name = "pack_quantity", precision = 14, scale = 3)
    private BigDecimal packQuantity;

    /** Sasia në njësi bazë — kjo hyn në stok. */
    @Column(name = "base_quantity", precision = 14, scale = 3)
    private BigDecimal baseQuantity;

    /** Çmimi për njësi bazë, jo për paketë. */
    @Column(name = "unit_price", precision = 14, scale = 5)
    private BigDecimal unitPrice;

    @Column(name = "line_total", precision = 14, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "match_status", nullable = false, length = 20)
    private String matchStatus = "UNMATCHED";

    protected PurchaseInvoiceItem() {
    }

    public PurchaseInvoiceItem(Tenant tenant, PurchaseInvoice invoice, int lineNo,
                               String lineText, BigDecimal packQuantity,
                               BigDecimal lineTotal) {
        this.tenant = tenant;
        this.invoice = invoice;
        this.lineNo = lineNo;
        this.lineText = lineText;
        this.packQuantity = packQuantity;
        this.lineTotal = lineTotal;
    }

    /**
     * Lidhja e rreshtit me një përbërës.
     *
     * Çmimi për njësi bazë llogaritet këtu: totali i rreshtit pjesëtuar
     * me sasinë totale në gram. Pikërisht kjo shifër hyn te kostoja
     * mesatare e stokut, dhe prej saj del kostoja e çdo pice.
     */
    public void matchTo(Ingredient ingredient, UUID mappingId,
                        BigDecimal baseQuantity, boolean autoMatched) {
        this.ingredient = ingredient;
        this.mappingId = mappingId;
        this.baseQuantity = baseQuantity;
        this.matchStatus = autoMatched ? "AUTO_MATCHED" : "CONFIRMED";

        if (lineTotal != null && baseQuantity != null && baseQuantity.signum() > 0) {
            this.unitPrice = lineTotal.divide(baseQuantity, 5, RoundingMode.HALF_UP);
        }
    }

    /** Rreshta që s'janë përbërës: transport, zbritje, shërbime. */
    public void ignore() {
        this.matchStatus = "IGNORED";
    }

    public void setExpiry(OffsetDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isMatched() {
        return ingredient != null
                && ("AUTO_MATCHED".equals(matchStatus) || "CONFIRMED".equals(matchStatus));
    }

    public boolean isIgnored() {
        return "IGNORED".equals(matchStatus);
    }

    public UUID getId() { return id; }
    public PurchaseInvoice getInvoice() { return invoice; }
    public int getLineNo() { return lineNo; }
    public String getLineText() { return lineText; }
    public Ingredient getIngredient() { return ingredient; }
    public UUID getMappingId() { return mappingId; }
    public BigDecimal getPackQuantity() { return packQuantity; }
    public BigDecimal getBaseQuantity() { return baseQuantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public String getMatchStatus() { return matchStatus; }
}