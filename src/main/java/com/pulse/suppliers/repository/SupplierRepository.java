package com.pulse.suppliers.repository;

import com.pulse.suppliers.domain.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    Optional<Supplier> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Supplier> findByTenantIdAndActiveTrueOrderByName(UUID tenantId);

    boolean existsByTenantIdAndName(UUID tenantId, String name);
}