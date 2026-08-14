package com.pulse.inventory.repository;

import com.pulse.inventory.domain.StockLevel;
import com.pulse.inventory.domain.StockLevelId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface StockLevelRepository extends JpaRepository<StockLevel, StockLevelId> {

    /**
     * ZBRITJA ATOMIKE — zemra e performancës së këtij moduli.
     *
     * Një UPDATE i vetëm, pa lexim paraprak. Postgres e bllokon
     * rreshtin për mikrosekonda dhe e liron menjëherë.
     *
     * Pse jo load-modify-save me JPA:
     *   1. Do të kërkonte SELECT + UPDATE = dy round-trip
     *   2. Do të kërkonte bllokim optimist, që gjatë pikut do të
     *      dështonte kur pesë porosi prekin të njëjtin djathë
     *   3. Postgres e garanton vetë atomicitetin e "quantity - X"
     *
     * ON CONFLICT: nëse rreshti s'ekziston, krijohet me sasi negative.
     * Kjo është e qëllimshme — stoku negativ lejohet dhe sinjalizohet,
     * sepse bllokimi i porosisë do të thoshte humbje të drejtpërdrejtë
     * parash për restorantin.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
           INSERT INTO stock_levels (tenant_id, location_id, ingredient_id, quantity, avg_unit_cost, updated_at)
           VALUES (:tenantId, :locationId, :ingredientId, :delta, 0, now())
           ON CONFLICT (location_id, ingredient_id)
           DO UPDATE SET quantity = stock_levels.quantity + :delta,
                         updated_at = now()
           """, nativeQuery = true)
    void applyDelta(@Param("tenantId") UUID tenantId,
                    @Param("locationId") UUID locationId,
                    @Param("ingredientId") UUID ingredientId,
                    @Param("delta") BigDecimal delta);

    /**
     * Hyrja e mallit: përveç sasisë, rillogarit koston mesatare
     * të ponderuar. Formula ndodh brenda databazës, në një veprim.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
           INSERT INTO stock_levels (tenant_id, location_id, ingredient_id, quantity, avg_unit_cost, updated_at)
           VALUES (:tenantId, :locationId, :ingredientId, :qty, :unitCost, now())
           ON CONFLICT (location_id, ingredient_id)
           DO UPDATE SET
               avg_unit_cost = CASE
                   WHEN stock_levels.quantity + :qty <= 0 THEN :unitCost
                   ELSE (stock_levels.quantity * stock_levels.avg_unit_cost + :qty * :unitCost)
                        / (stock_levels.quantity + :qty)
               END,
               quantity = stock_levels.quantity + :qty,
               updated_at = now()
           """, nativeQuery = true)
    void applyPurchase(@Param("tenantId") UUID tenantId,
                       @Param("locationId") UUID locationId,
                       @Param("ingredientId") UUID ingredientId,
                       @Param("qty") BigDecimal qty,
                       @Param("unitCost") BigDecimal unitCost);

    /**
     * Vetëm përbërësit që na duhen për këtë porosi.
     *
     * findByLocationId do të sillte të gjithë — për një restorant me
     * 300 përbërës kjo do të thoshte 300 rreshta të lexuar për çdo
     * porosi, ndërsa na duhen 8-12.
     */
    @Query("""
           select sl from StockLevel sl
           where sl.locationId = :locationId and sl.ingredientId in :ingredientIds
           """)
    List<StockLevel> findByLocationAndIngredients(
            @Param("locationId") UUID locationId,
            @Param("ingredientIds") Collection<UUID> ingredientIds);

    List<StockLevel> findByLocationId(UUID locationId);

    @Query("""
           select sl from StockLevel sl
           where sl.locationId = :locationId and sl.quantity <= 0
           """)
    List<StockLevel> findDepletedAt(@Param("locationId") UUID locationId);
}