package com.pulse.tax.service;

import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tax.api.CreateTaxRateRequest;
import com.pulse.tax.domain.TaxGroup;
import com.pulse.tax.domain.TaxRate;
import com.pulse.tax.repository.TaxGroupRepository;
import com.pulse.tax.repository.TaxRateRepository;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class TaxService {

    private final TaxGroupRepository groups;
    private final TaxRateRepository rates;
    private final TenantRepository tenants;

    public TaxService(TaxGroupRepository groups, TaxRateRepository rates,
                      TenantRepository tenants) {
        this.groups = groups;
        this.rates = rates;
        this.tenants = tenants;
    }

    // ---------------- Grupet ----------------

    @Transactional
    public TaxGroup createGroup(UUID tenantId, String code, String name, boolean isDefault) {
        Tenant tenant = requireTenant(tenantId);

        if (groups.existsByTenantIdAndCode(tenantId, code)) {
            throw new DuplicateResourceException("Grupi i taksës ekziston: " + code);
        }

        // Vetëm një i parazgjedhur: constraint-i unik i pjesshëm do ta
        // refuzonte të dytin, prandaj kontrollohet këtu me mesazh të qartë.
        if (isDefault && groups.findByTenantIdAndDefaultGroupTrue(tenantId).isPresent()) {
            throw new DuplicateResourceException(
                    "Ekziston tashmë një grup i parazgjedhur — hiqe atë së pari");
        }

        return groups.save(new TaxGroup(tenant, code, name, isDefault));
    }

    @Transactional(readOnly = true)
    public List<TaxGroup> listGroups(UUID tenantId) {
        return groups.findByTenantIdOrderByName(tenantId);
    }

    // ---------------- Normat ----------------

    @Transactional
    public TaxRate createRate(UUID tenantId, CreateTaxRateRequest request) {
        Tenant tenant = requireTenant(tenantId);

        TaxGroup group = groups.findByIdAndTenantId(request.taxGroupId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Grupi i taksës nuk u gjet: " + request.taxGroupId()));

        return rates.save(new TaxRate(
                tenant, group.getId(), request.locationId(),
                request.jurisdictionLevel(), request.jurisdictionName(),
                request.rate(), request.appliesToType(), request.compound(),
                request.validFrom()));
    }

    @Transactional(readOnly = true)
    public List<TaxRate> listRates(UUID tenantId) {
        return rates.findActiveForTenant(tenantId);
    }

    @Transactional(readOnly = true)
    public List<TaxRate> ratesForGroup(UUID tenantId, UUID groupId) {
        return rates.findByTenantIdAndTaxGroupId(tenantId, groupId);
    }

    /**
     * Norma nuk fshihet — i vendoset data e skadimit.
     *
     * Faturat e vjetra ruajnë normën si snapshot, por historiku i
     * konfigurimit duhet të mbetet i lexueshëm: nëse dikush pyet pse
     * shitja e marsit u taksua 8.25%, përgjigjja duhet të ekzistojë.
     */
    @Transactional
    public TaxRate expireRate(UUID rateId, UUID tenantId, LocalDate on) {
        TaxRate rate = rates.findById(rateId)
                .filter(r -> r.getTenant().getId().equals(tenantId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Norma nuk u gjet: " + rateId));

        rate.expire(on == null ? LocalDate.now() : on);
        return rates.save(rate);
    }

    private Tenant requireTenant(UUID tenantId) {
        return tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));
    }
}