package com.pulse.tables.repository;

import com.pulse.tables.domain.DiningTable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiningTableRepository extends JpaRepository<DiningTable, UUID> {

    Optional<DiningTable> findByIdAndTenantId(UUID id, UUID tenantId);

    List<DiningTable> findByLocationIdAndActiveTrueOrderByLabel(UUID locationId);

    List<DiningTable> findByMergedIntoId(UUID primaryId);

    boolean existsByLocationIdAndLabel(UUID locationId, String label);
}