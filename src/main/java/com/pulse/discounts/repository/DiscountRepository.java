package com.pulse.discounts.repository;

import com.pulse.discounts.domain.Discount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DiscountRepository extends JpaRepository<Discount, UUID> {

    Optional<Discount> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Discount> findByTenantIdAndActiveTrueOrderByName(UUID tenantId);

    boolean existsByTenantIdAndName(UUID tenantId, String name);
}