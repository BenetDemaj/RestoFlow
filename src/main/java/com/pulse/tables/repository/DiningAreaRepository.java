package com.pulse.tables.repository;

import com.pulse.tables.domain.DiningArea;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiningAreaRepository extends JpaRepository<DiningArea, UUID> {

    Optional<DiningArea> findByIdAndTenantId(UUID id, UUID tenantId);

    List<DiningArea> findByLocationIdOrderBySortOrderAscNameAsc(UUID locationId);
}