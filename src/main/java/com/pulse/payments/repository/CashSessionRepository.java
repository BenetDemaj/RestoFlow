package com.pulse.payments.repository;

import com.pulse.payments.domain.CashSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CashSessionRepository extends JpaRepository<CashSession, UUID> {

    Optional<CashSession> findByLocationIdAndStatus(UUID locationId, String status);

    Optional<CashSession> findByIdAndTenantId(UUID id, UUID tenantId);

    List<CashSession> findByLocationIdOrderByOpenedAtDesc(UUID locationId);
}