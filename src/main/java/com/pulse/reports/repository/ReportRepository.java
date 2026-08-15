package com.pulse.reports.repository;

import com.pulse.orders.domain.Order;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Raportet lexojnë mijëra rreshta, jo dhjetëra.
 *
 * Prandaj çdo query këtu bën agregimin NË DATABAZË dhe kthen vetëm
 * rezultatin. Ngarkimi i entiteteve dhe mbledhja në Java do të sillte
 * dhjetëra mijëra objekte për një raport mujor — dhe do ta mbyste
 * memorien pa asnjë përfitim.
 */
public interface ReportRepository extends JpaRepository<Order, UUID> {

    /** Përmbledhja e një dite pune, me një skanim të vetëm. */
    @Query(value = """
           SELECT
               COUNT(*)                                    AS order_count,
               COALESCE(SUM(o.guest_count), 0)             AS guest_count,
               COALESCE(SUM(o.subtotal), 0)                AS gross_sales,
               COALESCE(SUM(o.discount_total), 0)          AS discounts,
               COALESCE(SUM(o.total), 0)                   AS net_sales,
               COALESCE(SUM(o.tax_total), 0)               AS tax_total,
               COALESCE(SUM(o.tip_total), 0)               AS tips,
               COALESCE(SUM(o.cost_total), 0)              AS food_cost,
               BOOL_AND(NOT EXISTS (
                   SELECT 1 FROM order_items oi
                   WHERE oi.order_id = o.id
                     AND oi.status <> 'VOID'
                     AND oi.cost_status = 'NO_RECIPE'
               ))                                          AS cost_complete
           FROM orders o
           WHERE o.location_id = :locationId
             AND o.business_date = :businessDate
             AND o.status = 'CLOSED'
           """, nativeQuery = true)
    Object[] dailySummary(@Param("locationId") UUID locationId,
                          @Param("businessDate") LocalDate businessDate);

    /** Përmbledhje për një interval — për grafikun e trendit. */
    @Query(value = """
           SELECT
               o.business_date,
               COUNT(*),
               COALESCE(SUM(o.total), 0),
               COALESCE(SUM(o.cost_total), 0)
           FROM orders o
           WHERE o.location_id = :locationId
             AND o.business_date BETWEEN :from AND :to
             AND o.status = 'CLOSED'
           GROUP BY o.business_date
           ORDER BY o.business_date
           """, nativeQuery = true)
    List<Object[]> salesTrend(@Param("locationId") UUID locationId,
                              @Param("from") LocalDate from,
                              @Param("to") LocalDate to);

    /**
     * Performanca për produkt.
     *
     * Përdor line_cost, jo unit_cost × quantity — kostoja e rreshtit
     * është vlera autoritative, pikërisht ndreqja që bëmë më herët.
     * Renditja sipas fitimit, jo sipas shitjes: produkti më i shitur
     * shpesh nuk është ai që sjell më shumë para.
     */
    @Query(value = """
           SELECT
               CAST(oi.product_id AS varchar),
               oi.product_name,
               oi.variant_name,
               SUM(oi.quantity)                            AS qty,
               SUM(oi.line_total)                          AS revenue,
               SUM(oi.line_cost)                           AS cost,
               BOOL_AND(oi.cost_status = 'COSTED')         AS cost_known
           FROM order_items oi
           JOIN orders o ON o.id = oi.order_id
           WHERE o.location_id = :locationId
             AND o.business_date BETWEEN :from AND :to
             AND o.status = 'CLOSED'
             AND oi.status <> 'VOID'
           GROUP BY oi.product_id, oi.product_name, oi.variant_name
           ORDER BY SUM(oi.line_total) - SUM(oi.line_cost) DESC
           """, nativeQuery = true)
    List<Object[]> productPerformance(@Param("locationId") UUID locationId,
                                      @Param("from") LocalDate from,
                                      @Param("to") LocalDate to);

    /** Sa u arkëtua me çdo metodë — barazimi i ditës. */
    @Query(value = """
           SELECT
               p.method,
               COUNT(*),
               COALESCE(SUM(p.amount), 0),
               COALESCE(SUM(p.tip_amount), 0)
           FROM payments p
           WHERE p.location_id = :locationId
             AND p.status = 'CAPTURED'
             AND p.created_at >= :from
             AND p.created_at < :to
           GROUP BY p.method
           ORDER BY SUM(p.amount) DESC
           """, nativeQuery = true)
    List<Object[]> paymentBreakdown(@Param("locationId") UUID locationId,
                                    @Param("from") OffsetDateTime from,
                                    @Param("to") OffsetDateTime to);

    /** Gjendja e depos me alarmet e stokut të ulët. */
    @Query(value = """
           SELECT
               CAST(i.id AS varchar),
               i.name,
               i.base_unit,
               sl.quantity,
               i.low_stock_threshold,
               sl.avg_unit_cost,
               sl.quantity * sl.avg_unit_cost              AS stock_value,
               CASE
                   WHEN sl.quantity <= 0 THEN 'OUT'
                   WHEN i.low_stock_threshold IS NOT NULL
                        AND sl.quantity <= i.low_stock_threshold THEN 'LOW'
                   ELSE 'OK'
               END                                          AS alert
           FROM stock_levels sl
           JOIN ingredients i ON i.id = sl.ingredient_id
           WHERE sl.location_id = :locationId
             AND i.is_active = TRUE
           ORDER BY
               CASE
                   WHEN sl.quantity <= 0 THEN 0
                   WHEN i.low_stock_threshold IS NOT NULL
                        AND sl.quantity <= i.low_stock_threshold THEN 1
                   ELSE 2
               END,
               i.name
           """, nativeQuery = true)
    List<Object[]> stockReport(@Param("locationId") UUID locationId);

    /**
     * Historiku i të gjithë përbërësve.
     *
     * Dy metoda të ndara në vend të njërës me NULL: Postgres nuk e
     * përcakton dot tipin e një parametri NULL, dhe query-ja dështon.
     * Kufizimi bëhet me Pageable — LIMIT si parametër i lidhur nuk
     * pranohet në query native.
     */
    @Query(value = """
           SELECT
               CAST(sm.id AS varchar),
               i.name,
               sm.quantity_delta,
               sm.movement_type,
               sm.reference_type,
               CAST(sm.reference_id AS varchar),
               sm.unit_cost,
               sm.created_at
           FROM stock_movements sm
           JOIN ingredients i ON i.id = sm.ingredient_id
           WHERE sm.location_id = :locationId
             AND sm.created_at >= :from
           ORDER BY sm.created_at DESC
           """, nativeQuery = true)
    List<Object[]> movementsAll(@Param("locationId") UUID locationId,
                                @Param("from") OffsetDateTime from,
                                Pageable pageable);

    /** Historiku i një përbërësi të vetëm — "ku shkoi djathi". */
    @Query(value = """
           SELECT
               CAST(sm.id AS varchar),
               i.name,
               sm.quantity_delta,
               sm.movement_type,
               sm.reference_type,
               CAST(sm.reference_id AS varchar),
               sm.unit_cost,
               sm.created_at
           FROM stock_movements sm
           JOIN ingredients i ON i.id = sm.ingredient_id
           WHERE sm.location_id = :locationId
             AND sm.ingredient_id = :ingredientId
             AND sm.created_at >= :from
           ORDER BY sm.created_at DESC
           """, nativeQuery = true)
    List<Object[]> movementsFor(@Param("locationId") UUID locationId,
                                @Param("ingredientId") UUID ingredientId,
                                @Param("from") OffsetDateTime from,
                                Pageable pageable);
}