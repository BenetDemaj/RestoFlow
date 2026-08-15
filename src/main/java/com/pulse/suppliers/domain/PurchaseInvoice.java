package com.pulse.suppliers.domain;

import com.pulse.tenants.domain.Tenant;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "purchase_invoices")
public class PurchaseInvoice {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @Column(name = "invoice_number", length = 80)
    private String invoiceNumber;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(precision = 14, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "tax_amount", precision = 14, scale = 2)
    private BigDecimal taxAmount;

    @Column(precision = 14, scale = 2)
    private BigDecimal total;

    @Column(nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(nullable = false, length = 20)
    private String source = "MANUAL";

    @Column(name = "document_url", columnDefinition = "text")
    private String documentUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "ocr_raw", columnDefinition = "jsonb")
    private String ocrRaw;

    @Column(name = "confirmed_by")
    private UUID confirmedBy;

    @Column(name = "confirmed_at")
    private OffsetDateTime confirmedAt;

    @Column(name = "posted_at")
    private OffsetDateTime postedAt;

    @Column(columnDefinition = "text")
    private String note;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("lineNo ASC")
    private List<PurchaseInvoiceItem> items = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected PurchaseInvoice() {
    }

    public PurchaseInvoice(Tenant tenant, UUID locationId, Supplier supplier,
                           String invoiceNumber, LocalDate invoiceDate, String source) {
        this.tenant = tenant;
        this.locationId = locationId;
        this.supplier = supplier;
        this.invoiceNumber = invoiceNumber;
        this.invoiceDate = invoiceDate;
        if (source != null) this.source = source;
    }

    public void addItem(PurchaseInvoiceItem item) {
        items.add(item);
    }

    public void setDocument(String documentUrl, String ocrRaw) {
        this.documentUrl = documentUrl;
        this.ocrRaw = ocrRaw;
    }

    public void setAmounts(BigDecimal subtotal, BigDecimal taxAmount, BigDecimal total) {
        this.subtotal = subtotal;
        this.taxAmount = taxAmount;
        this.total = total;
    }

    public void setNote(String note) {
        this.note = note;
    }

    /**
     * Konfirmimi njerëzor — hapi që nuk hiqet kurrë.
     *
     * Vetëm pas kësaj stoku preket. Një gabim OCR-i që lexon 10 kg
     * në vend të 1 kg do të prishte të gjitha llogaritjet e kostos,
     * dhe askush s'do ta vinte re për javë të tëra.
     */
    public void confirm(UUID userId) {
        if (!"DRAFT".equals(status)) {
            throw new IllegalStateException("Vetëm faturat DRAFT mund të konfirmohen");
        }
        boolean allMatched = items.stream()
                .allMatch(i -> i.isMatched() || i.isIgnored());
        if (!allMatched) {
            throw new IllegalStateException(
                    "Të gjithë rreshtat duhet të përputhen ose të injorohen para konfirmimit");
        }
        this.status = "CONFIRMED";
        this.confirmedBy = userId;
        this.confirmedAt = OffsetDateTime.now();
    }

    /** Pasi stoku është rritur — fatura nuk preket më. */
    public void markPosted() {
        this.status = "POSTED";
        this.postedAt = OffsetDateTime.now();
    }

    public void cancel() {
        if ("POSTED".equals(status)) {
            throw new IllegalStateException(
                    "Fatura e postuar nuk anulohet — bëj korrigjim stoku");
        }
        this.status = "CANCELLED";
    }

    public boolean isDraft() { return "DRAFT".equals(status); }
    public boolean isConfirmed() { return "CONFIRMED".equals(status); }

    public UUID getId() { return id; }
    public Tenant getTenant() { return tenant; }
    public UUID getLocationId() { return locationId; }
    public Supplier getSupplier() { return supplier; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getTotal() { return total; }
    public String getStatus() { return status; }
    public String getSource() { return source; }
    public String getDocumentUrl() { return documentUrl; }
    public UUID getConfirmedBy() { return confirmedBy; }
    public OffsetDateTime getConfirmedAt() { return confirmedAt; }
    public String getNote() { return note; }
    public List<PurchaseInvoiceItem> getItems() { return List.copyOf(items); }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}