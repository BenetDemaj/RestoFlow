package com.pulse.tax.repository;

import com.pulse.tax.domain.TaxGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaxGroupRepository extends JpaRepository<TaxGroup, UUID> {

    Optional<TaxGroup> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<TaxGroup> findByTenantIdAndCode(UUID tenantId, String code);

    Optional<TaxGroup> findByTenantIdAndDefaultGroupTrue(UUID tenantId);

    List<TaxGroup> findByTenantIdOrderByName(UUID tenantId);

    boolean existsByTenantIdAndCode(UUID tenantId, String code);
}