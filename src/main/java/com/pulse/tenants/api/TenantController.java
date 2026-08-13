package com.pulse.tenants.api;

import com.pulse.shared.security.CurrentUser;
import com.pulse.tenants.service.TenantService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tenants")
public class TenantController {

    private final TenantService service;

    public TenantController(TenantService service) {
        this.service = service;
    }

    /** Vetëm tenanti yt. Lista e të gjithëve ishte rrjedhje e dhënash. */
    @GetMapping("/me")
    public TenantResponse me(CurrentUser user) {
        return TenantResponse.from(service.findById(user.tenantId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TenantResponse create(@Valid @RequestBody CreateTenantRequest request) {
        return TenantResponse.from(service.create(request.name(), request.slug()));
    }
}