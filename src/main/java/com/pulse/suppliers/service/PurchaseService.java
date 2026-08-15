package com.pulse.suppliers.service;

import com.pulse.inventory.domain.Ingredient;
import com.pulse.inventory.repository.IngredientRepository;
import com.pulse.inventory.service.StockService;
import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.suppliers.api.CreateInvoiceRequest;
import com.pulse.suppliers.domain.PurchaseInvoice;
import com.pulse.suppliers.domain.PurchaseInvoiceItem;
import com.pulse.suppliers.domain.Supplier;
import com.pulse.suppliers.domain.SupplierProductMapping;
import com.pulse.suppliers.repository.MappingRepository;
import com.pulse.suppliers.repository.PurchaseInvoiceRepository;
import com.pulse.suppliers.repository.SupplierRepository;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class PurchaseService {

    private final SupplierRepository suppliers;
    private final MappingRepository mappings;
    private final PurchaseInvoiceRepository invoices;
    private final IngredientRepository ingredients;
    private final TenantRepository tenants;
    private final StockService stock;
    private final InvoiceMatcher matcher;

    public PurchaseService(SupplierRepository suppliers, MappingRepository mappings,
                           PurchaseInvoiceRepository invoices,
                           IngredientRepository ingredients, TenantRepository tenants,
                           StockService stock, InvoiceMatcher matcher) {
        this.suppliers = suppliers;
        this.mappings = mappings;
        this.invoices = invoices;
        this.ingredients = ingredients;
        this.tenants = tenants;
        this.stock = stock;
        this.matcher = matcher;
    }

    // ---------------- Furnitorët ----------------

    @Transactional
    public Supplier createSupplier(UUID tenantId, String name, String taxNumber,
                                   String email, String phone, String address,
                                   String paymentTerms) {
        Tenant tenant = requireTenant(tenantId);

        if (suppliers.existsByTenantIdAndName(tenantId, name)) {
            throw new DuplicateResourceException("Furnitori ekziston: " + name);
        }

        Supplier supplier = new Supplier(tenant, name);
        supplier.updateContact(taxNumber, email, phone, address, paymentTerms);

        try {
            return suppliers.save(supplier);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException("Furnitori ekziston: " + name);
        }
    }

    @Transactional(readOnly = true)
    public List<Supplier> listSuppliers(UUID tenantId) {
        return suppliers.findByTenantIdAndActiveTrueOrderByName(tenantId);
    }

    // ---------------- Përputhjet ----------------

    @Transactional
    public SupplierProductMapping createMapping(UUID tenantId, UUID supplierId,
                                                UUID ingredientId, String supplierText,
                                                String barcode, BigDecimal packQuantity,
                                                String packLabel) {
        Tenant tenant = requireTenant(tenantId);

        Supplier supplier = supplierId == null ? null
                : suppliers.findByIdAndTenantId(supplierId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Furnitori nuk u gjet: " + supplierId));

        Ingredient ingredient = ingredients.findByIdAndTenantId(ingredientId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Përbërësi nuk u gjet: " + ingredientId));

        // Kontrolli para ruajtjes, jo kapja e përjashtimit: constraint-i
        // shkelet vetëm gjatë flush-it, dhe atëherë transaksioni ka rënë.
        if (supplierText != null
                && mappings.existsForText(tenantId, supplierId, supplierText)) {
            throw new DuplicateResourceException(
                    "Ky tekst është i lidhur tashmë me një përbërës");
        }

        return mappings.save(new SupplierProductMapping(
                tenant, supplier, ingredient, supplierText, barcode,
                packQuantity, packLabel));
    }

    @Transactional(readOnly = true)
    public List<SupplierProductMapping> listMappings(UUID tenantId) {
        return mappings.findAllForTenant(tenantId);
    }

    // ---------------- Faturat ----------------

    /**
     * Krijimi i faturës me përputhje automatike.
     *
     * Rreshtat që njihen shënohen AUTO_MATCHED; të tjerët mbeten
     * UNMATCHED dhe presin njeriun. Stoku NUK preket ende — fatura
     * është DRAFT derisa dikush ta konfirmojë.
     */
    @Transactional
    public PurchaseInvoice createInvoice(UUID tenantId, CreateInvoiceRequest request) {
        Tenant tenant = requireTenant(tenantId);

        Supplier supplier = request.supplierId() == null ? null
                : suppliers.findByIdAndTenantId(request.supplierId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Furnitori nuk u gjet: " + request.supplierId()));

        PurchaseInvoice invoice = new PurchaseInvoice(
                tenant, request.locationId(), supplier,
                request.invoiceNumber(), request.invoiceDate(), request.source());
        invoice.setDocument(request.documentUrl(), request.ocrRaw());
        invoice.setAmounts(request.subtotal(), request.taxAmount(), request.total());
        invoice.setNote(request.note());

        // Përputhjet e njohura ngarkohen NJË herë, jo për çdo rresht.
        List<SupplierProductMapping> known = supplier == null
                ? mappings.findAllForTenant(tenantId)
                : mappings.findForSupplier(tenantId, supplier.getId());

        int lineNo = 1;
        for (var line : request.items()) {
            PurchaseInvoiceItem item = new PurchaseInvoiceItem(
                    tenant, invoice, lineNo++, line.lineText(),
                    line.packQuantity(), line.lineTotal());

            Optional<SupplierProductMapping> found = matcher.match(line.lineText(), known);
            if (found.isPresent() && line.packQuantity() != null) {
                SupplierProductMapping m = found.get();
                item.matchTo(m.getIngredient(), m.getId(),
                        m.toBaseQuantity(line.packQuantity()), true);
            }

            invoice.addItem(item);
        }

        try {
            return invoices.save(invoice);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateResourceException(
                    "Kjo faturë ekziston tashmë për këtë furnitor");
        }
    }

    /**
     * Njeriu lidh një rresht që sistemi s'e njohu.
     *
     * Me createMapping=true, sistemi e mëson përputhjen për herën
     * tjetër — dhe kjo është arsyeja pse njohja automatike përmirësohet
     * me çdo faturë, pa asnjë algoritëm të zgjuar.
     */
    @Transactional
    public PurchaseInvoice matchLine(UUID invoiceId, UUID tenantId, int lineNo,
                                     UUID ingredientId, BigDecimal baseQuantity,
                                     boolean createMapping) {

        PurchaseInvoice invoice = requireInvoice(invoiceId, tenantId);
        if (!invoice.isDraft()) {
            throw new IllegalStateException("Vetëm faturat DRAFT mund të ndryshohen");
        }

        PurchaseInvoiceItem item = invoice.getItems().stream()
                .filter(i -> i.getLineNo() == lineNo)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Rreshti nuk u gjet: " + lineNo));

        Ingredient ingredient = ingredients.findByIdAndTenantId(ingredientId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Përbërësi nuk u gjet: " + ingredientId));

        item.matchTo(ingredient, null, baseQuantity, false);

        if (createMapping && item.getLineText() != null
                && item.getPackQuantity() != null
                && item.getPackQuantity().signum() > 0) {

            UUID supplierId = invoice.getSupplier() == null
                    ? null : invoice.getSupplier().getId();

            // Kontrolli para ruajtjes: përndryshe constraint-i shkelet
            // gjatë flush-it, pas bllokut try, dhe kërkesa dështon e tëra
            // edhe pse përputhja thjesht ekzistonte tashmë.
            boolean known = mappings.existsForText(tenantId, supplierId, item.getLineText());

            if (!known) {
                BigDecimal packSize = baseQuantity.divide(
                        item.getPackQuantity(), 3, RoundingMode.HALF_UP);

                mappings.save(new SupplierProductMapping(
                        invoice.getTenant(), invoice.getSupplier(), ingredient,
                        item.getLineText(), null, packSize, null));
            }
        }

        return invoices.save(invoice);
    }

    /** Rreshta që s'janë përbërës: transport, zbritje, shërbime. */
    @Transactional
    public PurchaseInvoice ignoreLine(UUID invoiceId, UUID tenantId, int lineNo) {
        PurchaseInvoice invoice = requireInvoice(invoiceId, tenantId);
        if (!invoice.isDraft()) {
            throw new IllegalStateException("Vetëm faturat DRAFT mund të ndryshohen");
        }

        invoice.getItems().stream()
                .filter(i -> i.getLineNo() == lineNo)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Rreshti nuk u gjet: " + lineNo))
                .ignore();

        return invoices.save(invoice);
    }

    /**
     * KONFIRMIMI DHE HYRJA NË STOK.
     *
     * Ky është momenti kur fatura bëhet inventar. Të gjitha ndodhin
     * brenda një transaksioni: nëse njëri rresht dështon, asnjë nuk
     * hyn — përndryshe stoku do të mbetej gjysmë i përditësuar.
     *
     * Kostoja mesatare e ponderuar rillogaritet nga applyPurchase,
     * dhe prej saj del kostoja e çdo pice të shitur më pas.
     */
    @Transactional
    public PurchaseInvoice confirmAndPost(UUID invoiceId, UUID tenantId, UUID userId) {

        PurchaseInvoice invoice = requireInvoice(invoiceId, tenantId);
        invoice.confirm(userId);

        String reference = "Fatura " + (invoice.getInvoiceNumber() == null
                ? invoice.getId().toString() : invoice.getInvoiceNumber());

        for (PurchaseInvoiceItem item : invoice.getItems()) {
            if (!item.isMatched() || item.getBaseQuantity() == null) {
                continue;
            }

            stock.receiveStock(
                    tenantId,
                    invoice.getLocationId(),
                    item.getIngredient().getId(),
                    item.getBaseQuantity(),
                    item.getUnitPrice(),
                    userId,
                    reference);

            // Përputhja bëhet më e besueshme me çdo konfirmim njerëzor.
            if (item.getMappingId() != null) {
                mappings.findById(item.getMappingId())
                        .ifPresent(m -> m.recordConfirmation(item.getUnitPrice()));
            }
        }

        invoice.markPosted();
        return invoices.save(invoice);
    }

    @Transactional(readOnly = true)
    public PurchaseInvoice findInvoice(UUID invoiceId, UUID tenantId) {
        return requireInvoice(invoiceId, tenantId);
    }

    @Transactional(readOnly = true)
    public List<PurchaseInvoice> pendingInvoices(UUID locationId) {
        return invoices.findPending(locationId);
    }

    // ---------------- ndihmëse ----------------

    private PurchaseInvoice requireInvoice(UUID invoiceId, UUID tenantId) {
        return invoices.findByIdWithItems(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Fatura nuk u gjet: " + invoiceId));
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));
    }
}