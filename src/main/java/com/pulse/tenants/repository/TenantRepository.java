package com.pulse.tenants.repository;

import com.pulse.tenants.domain.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {

    boolean existsBySlug(String slug);

    Optional<Tenant> findBySlug(String slug);

    /**
     * Identifikuesit e të gjithë tenant-ëve.
     *
     * Lexohet nga OutboxPublisher-i PA kontekst tenanti — dhe pikërisht
     * kjo është arsyeja pse politika `tenant_self` (V14) lejon leximin
     * kur current_tenant_id() është NULL. Pa këtë derë të vetme, një
     * proces i planifikuar s'do të kishte nga ku ta merrte listën e
     * tenant-ëve për të cilët duhet të punojë.
     *
     * Përfshihen edhe tenant-ët jo-aktivë: eventet e shkruara para
     * pezullimit duhet të kullojnë, jo të grumbullohen përgjithmonë.
     */
    @Query("select t.id from Tenant t")
    List<UUID> findAllIds();
}
