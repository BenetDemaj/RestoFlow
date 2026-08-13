package com.pulse.tenants.service;

import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Address;
import com.pulse.tenants.domain.Location;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.LocationRepository;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Service
public class LocationService {

    private final LocationRepository locations;
    private final TenantRepository tenants;

    public LocationService(LocationRepository locations, TenantRepository tenants) {
        this.locations = locations;
        this.tenants = tenants;
    }

    @Transactional
    public Location create(UUID tenantId, String name, Address address,
                           String timezone, LocalTime businessDayStart) {

        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant nuk u gjet: " + tenantId));

        if (locations.existsByTenantIdAndName(tenantId, name)) {
            throw duplicate(name);
        }

        try {
            return locations.save(
                    new Location(tenant, name, address, timezone, businessDayStart));
        } catch (DataIntegrityViolationException e) {
            // Rrjeta e sigurisë: dy kërkesa të njëkohshme e kaluan
            // kontrollin më lart, por constraint-i i databazës kapi njërën.
            throw duplicate(name);
        }
    }

    @Transactional(readOnly = true)
    public List<Location> findByTenant(UUID tenantId) {
        return locations.findByTenantIdOrderByName(tenantId);
    }

    @Transactional(readOnly = true)
    public Location findById(UUID id, UUID tenantId) {
        return locations.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lokacioni nuk u gjet: " + id));
    }

    private DuplicateResourceException duplicate(String name) {
        return new DuplicateResourceException(
                "Ky tenant ka tashmë një lokacion me emrin: " + name);
    }
}