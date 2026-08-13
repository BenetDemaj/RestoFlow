package com.pulse.menu.repository;

import com.pulse.menu.domain.ProductModifierGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProductModifierGroupRepository
        extends JpaRepository<ProductModifierGroup, UUID> {

    /** Lidhjet produkt↔grup për një set produktesh, me një query. */
    @Query("""
           select pmg from ProductModifierGroup pmg
           join fetch pmg.modifierGroup g
           where pmg.product.id in :productIds
           order by pmg.sortOrder
           """)
    List<ProductModifierGroup> findByProductIds(
            @Param("productIds") Collection<UUID> productIds);

    boolean existsByProductIdAndModifierGroupId(UUID productId, UUID modifierGroupId);
}