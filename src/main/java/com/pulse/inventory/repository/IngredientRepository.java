package com.pulse.inventory.repository;

import com.pulse.inventory.domain.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    Optional<Ingredient> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Ingredient> findByTenantIdAndActiveTrueOrderByName(UUID tenantId);

    boolean existsByTenantIdAndName(UUID tenantId, String name);
}