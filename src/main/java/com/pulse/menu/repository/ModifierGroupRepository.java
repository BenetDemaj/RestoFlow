package com.pulse.menu.repository;

import com.pulse.menu.domain.ModifierGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ModifierGroupRepository extends JpaRepository<ModifierGroup, UUID> {

    Optional<ModifierGroup> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("""
           select distinct g from ModifierGroup g
           left join fetch g.modifiers m
           where g.tenant.id = :tenantId and g.active = true
           order by g.sortOrder, g.name
           """)
    List<ModifierGroup> findAllWithModifiers(@Param("tenantId") UUID tenantId);
}