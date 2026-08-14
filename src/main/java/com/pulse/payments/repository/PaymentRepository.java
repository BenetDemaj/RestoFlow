package com.pulse.payments.repository;

import com.pulse.payments.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Payment> findByTenantIdAndIdempotencyKey(UUID tenantId, String idempotencyKey);

    List<Payment> findByOrderIdOrderByCreatedAt(UUID orderId);

    /**
     * Sa para në dorë duhet të ketë sirtari sipas sistemit.
     * Bakshishi me kartë nuk hyn — ai shkon te llogaria bankare,
     * jo në sirtar.
     */
    @Query("""
           select coalesce(sum(p.amount + p.tipAmount), 0)
           from Payment p
           where p.cashSessionId = :sessionId
             and p.method = com.pulse.payments.domain.PaymentMethod.CASH
             and p.status = com.pulse.payments.domain.PaymentStatus.CAPTURED
           """)
    BigDecimal cashTotalForSession(@Param("sessionId") UUID sessionId);
}