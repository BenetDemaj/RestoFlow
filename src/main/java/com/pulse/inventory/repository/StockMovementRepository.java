package com.pulse.inventory.repository;

import com.pulse.inventory.domain.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    /** "Ku më shkuan 3kg djathë sot?" — me pagination, sepse regjistri rritet pa fund. */
    Page<StockMovement> findByLocationIdAndIngredientIdOrderByCreatedAtDesc(
            UUID locationId, UUID ingredientId, Pageable pageable);

    /** Cilat lëvizje i takojnë kësaj porosie — për anulim. */
    List<StockMovement> findByReferenceTypeAndReferenceId(String referenceType, UUID referenceId);
}