package com.pulse.tenants.repository;

import com.pulse.tenants.domain.Location;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LocationRepository extends JpaRepository<Location, UUID> {

    List<Location> findByTenantIdOrderByName(UUID tenantId);

    boolean existsByTenantIdAndName(UUID tenantId, String name);

    /**
     * ZËVENDËSON findById. Kurrë mos kërko një entitet vetëm me ID —
     * gjithmonë bashkë me tenantin. Përndryshe një ID e vjedhur nga
     * një tenant tjetër kthen të dhëna që s'duhen parë.
     */
    Optional<Location> findByIdAndTenantId(UUID id, UUID tenantId);
}