package com.pulse.tables.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.tables.service.TableService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TableController {

    private final TableService service;

    public TableController(TableService service) {
        this.service = service;
    }

    // ---------------- Zonat ----------------

    @GetMapping("/areas")
    public List<AreaResponse> areas(@RequestParam UUID locationId, CurrentUser user) {
        check(user, locationId);
        return service.listAreas(locationId).stream()
                .map(AreaResponse::from)
                .toList();
    }

    @PostMapping("/areas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public AreaResponse createArea(@Valid @RequestBody CreateAreaRequest request,
                                   CurrentUser user) {
        check(user, request.locationId());
        return AreaResponse.from(service.createArea(
                user.tenantId(), request.locationId(), request.name(), request.order()));
    }

    // ---------------- Tavolinat ----------------

    /**
     * PAMJA E SALLËS — endpoint-i që monitori i kamarierit thërret
     * çdo pak sekonda. Tri query, pavarësisht sa tavolina ka.
     */
    @GetMapping("/floor")
    public List<FloorTableResponse> floor(@RequestParam UUID locationId, CurrentUser user) {
        check(user, locationId);
        return service.floorView(locationId).stream()
                .map(FloorTableResponse::from)
                .toList();
    }

    @PostMapping("/tables")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public TableResponse createTable(@Valid @RequestBody CreateTableRequest request,
                                     CurrentUser user) {
        check(user, request.locationId());
        return TableResponse.from(service.createTable(
                user.tenantId(), request.locationId(), request.areaId(),
                request.label(), request.seats()));
    }

    @PostMapping("/tables/{id}/occupy")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER','CASHIER')")
    public TableResponse occupy(@PathVariable UUID id, CurrentUser user) {
        return TableResponse.from(service.occupy(id, user.tenantId(), user.userId()));
    }

    /** Pas mbylljes së faturës: tavolina bëhet DIRTY, jo FREE. */
    @PostMapping("/tables/{id}/release")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER','CASHIER')")
    public TableResponse release(@PathVariable UUID id, CurrentUser user) {
        return TableResponse.from(service.release(id, user.tenantId()));
    }

    @PostMapping("/tables/{id}/clean")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER')")
    public TableResponse markClean(@PathVariable UUID id, CurrentUser user) {
        return TableResponse.from(service.markClean(id, user.tenantId()));
    }

    @PostMapping("/tables/{id}/reserve")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER')")
    public TableResponse reserve(@PathVariable UUID id, CurrentUser user) {
        return TableResponse.from(service.reserve(id, user.tenantId()));
    }

    /** Grupi i madh zë disa tavolina por paguan një faturë. */
    @PostMapping("/tables/{id}/merge")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER')")
    public TableResponse merge(@PathVariable UUID id,
                               @Valid @RequestBody MergeTableRequest request,
                               CurrentUser user) {
        return TableResponse.from(
                service.merge(id, request.primaryTableId(), user.tenantId()));
    }

    @PostMapping("/tables/{id}/unmerge")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','WAITER')")
    public TableResponse unmerge(@PathVariable UUID id, CurrentUser user) {
        return TableResponse.from(service.unmerge(id, user.tenantId()));
    }

    @PostMapping("/tables/{id}/waiter/{waiterId}")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public TableResponse assignWaiter(@PathVariable UUID id,
                                      @PathVariable UUID waiterId,
                                      CurrentUser user) {
        return TableResponse.from(service.assignWaiter(id, user.tenantId(), waiterId));
    }

    private void check(CurrentUser user, UUID locationId) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
    }
}