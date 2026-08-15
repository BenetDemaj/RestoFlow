package com.pulse.tax.repository;

import com.pulse.tax.domain.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TaxRateRepository extends JpaRepository<TaxRate, UUID> {

    /**
     * TË GJITHA normat e një tenanti me një query.
     *
     * Ngarkohen njëherësh dhe filtrimi bëhet në memorie: një restorant
     * ka 10-30 norma gjithsej, ndërsa një porosi mund të prekë 6 grupe
     * taksash. Kërkimi për grup do të bënte 6 query për porosi — dhe
     * 30 porosi në minutë do të bëheshin 180 query pa nevojë.
     *
     * Filtrimi sipas datës dhe llojit bëhet nga TaxRate.appliesTo().
     */
    @Query("""
           select r from TaxRate r
           where r.tenant.id = :tenantId
             and (r.validTo is null or r.validTo >= CURRENT_DATE)
           """)
    List<TaxRate> findActiveForTenant(@Param("tenantId") UUID tenantId);

    List<TaxRate> findByTenantIdAndTaxGroupId(UUID tenantId, UUID taxGroupId);
}