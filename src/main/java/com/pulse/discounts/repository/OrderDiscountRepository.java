package com.pulse.discounts.repository;

import com.pulse.discounts.domain.OrderDiscount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderDiscountRepository extends JpaRepository<OrderDiscount, UUID> {

    List<OrderDiscount> findByOrderIdOrderByCreatedAt(UUID orderId);

    Optional<OrderDiscount> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * RAPORTI QË E KAP ABUZIMIN.
     *
     * Kush jep më shumë zbritje, sa herë, dhe për sa vlerë. Nuk është
     * dëshmi vjedhjeje në vetvete — një kamarier i mirë mund të zgjidhë
     * më shumë ankesa. Por një person që jep dhjetëfishin e kolegëve
     * është pikërisht ajo që menaxheri duhet ta shohë.
     */
    @Query(value = """
           SELECT
               CAST(od.applied_by AS varchar),
               u.full_name,
               COUNT(*),
               COALESCE(SUM(od.amount), 0),
               COUNT(*) FILTER (WHERE od.approved_by IS NULL)
           FROM order_discounts od
           JOIN users u ON u.id = od.applied_by
           WHERE od.tenant_id = :tenantId
             AND od.created_at >= :from
             AND od.created_at < :to
           GROUP BY od.applied_by, u.full_name
           ORDER BY SUM(od.amount) DESC
           """, nativeQuery = true)
    List<Object[]> abuseReport(@Param("tenantId") UUID tenantId,
                               @Param("from") OffsetDateTime from,
                               @Param("to") OffsetDateTime to);
}