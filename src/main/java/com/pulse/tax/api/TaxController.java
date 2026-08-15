package com.pulse.tax.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.tax.service.TaxService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Konfigurimi i taksave është vetëm për pronarin.
 * Një normë e gabuar prek çdo faturë të lëshuar pas saj.
 */
@RestController
@RequestMapping("/api/v1/tax")
@PreAuthorize("hasRole('OWNER')")
public class TaxController {

    private final TaxService service;

    public TaxController(TaxService service) {
        this.service = service;
    }

    // ---------------- Grupet ----------------

    @GetMapping("/groups")
    public List<TaxGroupResponse> groups(CurrentUser user) {
        return service.listGroups(user.tenantId()).stream()
                .map(TaxGroupResponse::from)
                .toList();
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public TaxGroupResponse createGroup(@Valid @RequestBody CreateTaxGroupRequest request,
                                        CurrentUser user) {
        return TaxGroupResponse.from(service.createGroup(
                user.tenantId(), request.code(), request.name(), request.asDefault()));
    }

    // ---------------- Normat ----------------

    @GetMapping("/rates")
    public List<TaxRateResponse> rates(@RequestParam(required = false) UUID groupId,
                                       CurrentUser user) {
        var list = groupId == null
                ? service.listRates(user.tenantId())
                : service.ratesForGroup(user.tenantId(), groupId);

        return list.stream().map(TaxRateResponse::from).toList();
    }

    @PostMapping("/rates")
    @ResponseStatus(HttpStatus.CREATED)
    public TaxRateResponse createRate(@Valid @RequestBody CreateTaxRateRequest request,
                                      CurrentUser user) {
        return TaxRateResponse.from(service.createRate(user.tenantId(), request));
    }

    /** Norma nuk fshihet — i vendoset data e skadimit. */
    @PostMapping("/rates/{id}/expire")
    public TaxRateResponse expire(@PathVariable UUID id,
                                  @RequestParam(required = false)
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on,
                                  CurrentUser user) {
        return TaxRateResponse.from(service.expireRate(id, user.tenantId(), on));
    }
}