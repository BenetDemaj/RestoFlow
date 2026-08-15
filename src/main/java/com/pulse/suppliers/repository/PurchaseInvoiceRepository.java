package com.pulse.suppliers.repository;

import com.pulse.suppliers.domain.PurchaseInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseInvoiceRepository extends JpaRepository<PurchaseInvoice, UUID> {

    /** Fatura me rreshtat dhe përbërësit — një query. */
    /** Fatura me rreshtat, përbërësit dhe furnitorin — një query. */
    @Query("""
           select distinct pi from PurchaseInvoice pi
           left join fetch pi.supplier
           left join fetch pi.items i
           left join fetch i.ingredient
           where pi.id = :id and pi.tenant.id = :tenantId
           """)
    Optional<PurchaseInvoice> findByIdWithItems(@Param("id") UUID id,
                                                @Param("tenantId") UUID tenantId);

    /** Faturat që presin konfirmim — pamja e parë e menaxherit. */
    @Query("""
           select pi from PurchaseInvoice pi
           left join fetch pi.supplier
           where pi.locationId = :locationId and pi.status = 'DRAFT'
           order by pi.createdAt desc
           """)
    List<PurchaseInvoice> findPending(@Param("locationId") UUID locationId);

    @Query("""
           select pi from PurchaseInvoice pi
           left join fetch pi.supplier
           where pi.locationId = :locationId
           order by pi.createdAt desc
           """)
    List<PurchaseInvoice> findRecent(@Param("locationId") UUID locationId,
                                     org.springframework.data.domain.Pageable pageable);
}