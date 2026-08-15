package com.pulse.suppliers.domain;

import com.pulse.inventory.domain.Ingredient;
import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Përkthimi mes gjuhës së furnitorit dhe gjuhës sonë.
 *
 * Fatura shkruan "MOZZ. F.LATTE 2,5KG"; ne e dimë si "Djathë mozzarella",
 * 2500 gram për paketë. Kjo tabelë e mban atë lidhje, dhe pikërisht ajo
 * e bën automatizimin e faturave të mundur.
 */
@Entity
@Table(name = "supplier_product_mappings")
public class SupplierProductMapping {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    @Column(name = "supplier_text", length = 300)
    private String supplierText;

    @Column(length = 64)
    private String barcode;

    @Column(name = "pack_quantity", nullable = false, precision = 14, scale = 3)
    private BigDecimal packQuantity;

    @Column(name = "pack_label", length = 40)
    private String packLabel;

    @Column(name = "last_unit_cost", precision = 14, scale = 5)
    private BigDecimal lastUnitCost;

    /** Sa herë është vërtetuar nga një njeri. Sa më lart, aq më i besueshëm. */
    @Column(name = "times_confirmed", nullable = false)
    private int timesConfirmed;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected SupplierProductMapping() {
    }

    public SupplierProductMapping(Tenant tenant, Supplier supplier, Ingredient ingredient,
                                  String supplierText, String barcode,
                                  BigDecimal packQuantity, String packLabel) {
        if (supplierText == null && barcode == null) {
            throw new IllegalArgumentException(
                    "Duhet së paku teksti i faturës ose barkodi");
        }
        if (packQuantity == null || packQuantity.signum() <= 0) {
            throw new IllegalArgumentException("Sasia e paketës duhet të jetë pozitive");
        }
        this.tenant = tenant;
        this.supplier = supplier;
        this.ingredient = ingredient;
        this.supplierText = supplierText;
        this.barcode = barcode;
        this.packQuantity = packQuantity;
        this.packLabel = packLabel;
    }

    /** Sa njësi bazë japin kaq paketa. */
    public BigDecimal toBaseQuantity(BigDecimal packs) {
        return packQuantity.multiply(packs);
    }

    public void recordConfirmation(BigDecimal unitCost) {
        this.timesConfirmed++;
        if (unitCost != null) {
            this.lastUnitCost = unitCost;
        }
    }

    public UUID getId() { return id; }
    public Supplier getSupplier() { return supplier; }
    public Ingredient getIngredient() { return ingredient; }
    public String getSupplierText() { return supplierText; }
    public String getBarcode() { return barcode; }
    public BigDecimal getPackQuantity() { return packQuantity; }
    public String getPackLabel() { return packLabel; }
    public BigDecimal getLastUnitCost() { return lastUnitCost; }
    public int getTimesConfirmed() { return timesConfirmed; }
}