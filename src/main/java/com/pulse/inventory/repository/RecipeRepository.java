package com.pulse.inventory.repository;

import com.pulse.inventory.domain.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecipeRepository extends JpaRepository<Recipe, UUID> {

    /**
     * RRUGA E NXEHTË: të gjitha recetat e një porosie me NJË query.
     *
     * Një porosi mesatare ka 4-8 artikuj me 2-3 modifikues secili.
     * Pa këtë, do të bënim 20+ query për një porosi të vetme —
     * dhe 30 porosi në sekondë gjatë pikut do të mbytnin databazën.
     *
     * JOIN FETCH mbi items dhe ingredient: gjithçka vjen bashkë.
     */
    @Query("""
           select distinct r from Recipe r
           join fetch r.items i
           join fetch i.ingredient
           where r.tenant.id = :tenantId
             and r.active = true
             and (r.productId in :productIds or r.modifierId in :modifierIds)
           """)
    List<Recipe> findForOrder(@Param("tenantId") UUID tenantId,
                              @Param("productIds") Collection<UUID> productIds,
                              @Param("modifierIds") Collection<UUID> modifierIds);

    @Query("""
           select distinct r from Recipe r
           left join fetch r.items i
           left join fetch i.ingredient
           where r.id = :id and r.tenant.id = :tenantId
           """)
    Optional<Recipe> findByIdWithItems(@Param("id") UUID id,
                                       @Param("tenantId") UUID tenantId);

    @Query("""
           select r from Recipe r
           where r.tenant.id = :tenantId and r.productId = :productId and r.active = true
           """)
    List<Recipe> findByProduct(@Param("tenantId") UUID tenantId,
                               @Param("productId") UUID productId);
}