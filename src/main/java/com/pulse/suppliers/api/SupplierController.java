package com.pulse.suppliers.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.suppliers.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasAnyRole('OWNER','MANAGER')")
public class SupplierController {

    private final PurchaseService service;

    public SupplierController(PurchaseService service) {
        this.service = service;
    }

    // ---------------- Furnitorët ----------------

    @GetMapping("/suppliers")
    public List<SupplierResponse> suppliers(CurrentUser user) {
        return service.listSuppliers(user.tenantId()).stream()
                .map(SupplierResponse::from)
                .toList();
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierResponse createSupplier(@Valid @RequestBody CreateSupplierRequest request,
                                           CurrentUser user) {
        return SupplierResponse.from(service.createSupplier(
                user.tenantId(), request.name(), request.taxNumber(), request.email(),
                request.phone(), request.address(), request.paymentTerms()));
    }

    // ---------------- Përputhjet ----------------

    @GetMapping("/supplier-mappings")
    public List<MappingResponse> mappings(CurrentUser user) {
        return service.listMappings(user.tenantId()).stream()
                .map(MappingResponse::from)
                .toList();
    }

    @PostMapping("/supplier-mappings")
    @ResponseStatus(HttpStatus.CREATED)
    public MappingResponse createMapping(@Valid @RequestBody CreateMappingRequest request,
                                         CurrentUser user) {
        return MappingResponse.from(service.createMapping(
                user.tenantId(), request.supplierId(), request.ingredientId(),
                request.supplierText(), request.barcode(),
                request.packQuantity(), request.packLabel()));
    }

    // ---------------- Faturat ----------------

    @PostMapping("/purchase-invoices")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse createInvoice(@Valid @RequestBody CreateInvoiceRequest request,
                                         CurrentUser user) {
        if (!user.canAccessLocation(request.locationId())) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return InvoiceResponse.from(service.createInvoice(user.tenantId(), request));
    }

    @GetMapping("/purchase-invoices/{id}")
    public InvoiceResponse invoice(@PathVariable UUID id, CurrentUser user) {
        return InvoiceResponse.from(service.findInvoice(id, user.tenantId()));
    }

    /** Faturat që presin konfirmim. */
    @GetMapping("/purchase-invoices")
    public List<InvoiceResponse> pending(@RequestParam UUID locationId, CurrentUser user) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return service.pendingInvoices(locationId).stream()
                .map(InvoiceResponse::from)
                .toList();
    }

    /** Njeriu lidh një rresht që sistemi s'e njohu. */
    @PostMapping("/purchase-invoices/{id}/lines/{lineNo}/match")
    public InvoiceResponse matchLine(@PathVariable UUID id,
                                     @PathVariable int lineNo,
                                     @Valid @RequestBody MatchLineRequest request,
                                     CurrentUser user) {
        return InvoiceResponse.from(service.matchLine(
                id, user.tenantId(), lineNo, request.ingredientId(),
                request.baseQuantity(), request.shouldCreateMapping()));
    }

    /** Rreshta që s'janë përbërës: transport, zbritje, shërbime. */
    @PostMapping("/purchase-invoices/{id}/lines/{lineNo}/ignore")
    public InvoiceResponse ignoreLine(@PathVariable UUID id,
                                      @PathVariable int lineNo,
                                      CurrentUser user) {
        return InvoiceResponse.from(service.ignoreLine(id, user.tenantId(), lineNo));
    }

    /**
     * Konfirmimi njerëzor — momenti kur fatura bëhet stok.
     * Hapi që nuk hiqet kurrë, sado e mirë të bëhet njohja automatike.
     */
    @PostMapping("/purchase-invoices/{id}/confirm")
    public InvoiceResponse confirm(@PathVariable UUID id, CurrentUser user) {
        return InvoiceResponse.from(
                service.confirmAndPost(id, user.tenantId(), user.userId()));
    }
}