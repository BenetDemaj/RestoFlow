package com.pulse.tenants.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.tenants.domain.Address;
import com.pulse.tenants.service.LocationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @GetMapping
    public List<LocationResponse> list(CurrentUser user) {
        return service.findByTenant(user.tenantId()).stream()
                .map(LocationResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public LocationResponse getOne(@PathVariable UUID id, CurrentUser user) {
        return LocationResponse.from(service.findById(id, user.tenantId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OWNER')")
    public LocationResponse create(@Valid @RequestBody CreateLocationRequest request,
                                   CurrentUser user) {
        Address address = new Address(
                request.addressLine1(), request.city(), request.county(),
                request.stateCode(), request.postalCode());

        return LocationResponse.from(service.create(
                user.tenantId(), request.name(), address,
                request.timezone(), request.businessDayStart()));
    }
}