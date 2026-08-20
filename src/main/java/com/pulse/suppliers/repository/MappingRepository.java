package com.pulse.suppliers.repository;

import com.pulse.suppliers.domain.SupplierProductMapping;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Përputhjet mes tekstit të faturës dhe përbërësve tanë.
 *
 * Çdo query bën JOIN FETCH mbi ingredient DHE supplier, sepse
 * MappingResponse i lexon të dyja emrat. Pa këtë, serializimi te
 * controller-i dështon me LazyInitializationException — sesioni
 * është mbyllur atje, dhe open-in-view është i çaktivizuar me qëllim.
 *
 * LEFT për supplier: një përputhje mund të jetë e përgjithshme,
 * pa u lidhur me asnjë furnitor të caktuar.
 */
public interface MappingRepository extends JpaRepository<SupplierProductMapping, UUID> {

    Optional<SupplierProductMapping> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Të gjitha përputhjet e njohura të një furnitori me NJË query.
     *
     * Ngarkohen njëherësh dhe kërkimi bëhet në memorie: një faturë me
     * 40 rreshta do të bënte 40 query nëse do t'i kërkonim një nga një.
     */
    @Query("""
           select m from SupplierProductMapping m
           join fetch m.ingredient
           left join fetch m.supplier
           where m.tenant.id = :tenantId
             and (m.supplier.id = :supplierId or m.supplier is null)
           """)
    List<SupplierProductMapping> findForSupplier(@Param("tenantId") UUID tenantId,
                                                 @Param("supplierId") UUID supplierId);

    @Query("""
           select m from SupplierProductMapping m
           join fetch m.ingredient
           left join fetch m.supplier
           where m.tenant.id = :tenantId and m.barcode = :barcode
           """)
    Optional<SupplierProductMapping> findByBarcode(@Param("tenantId") UUID tenantId,
                                                   @Param("barcode") String barcode);

    @Query("""
           select m from SupplierProductMapping m
           join fetch m.ingredient
           left join fetch m.supplier
           where m.tenant.id = :tenantId
           order by m.ingredient.name
           """)
    List<SupplierProductMapping> findAllForTenant(@Param("tenantId") UUID tenantId);

    /**
     * A ekziston tashmë një përputhje për këtë tekst?
     * Kontrollohet para ruajtjes, sepse constraint-i unik shkelet
     * vetëm gjatë flush-it — kur transaksioni ka rënë tashmë.
     */
    @Query("""
           select count(m) > 0 from SupplierProductMapping m
           where m.tenant.id = :tenantId
             and lower(m.supplierText) = lower(:text)
             and (:supplierId is null or m.supplier.id = :supplierId)
           """)
    boolean existsForText(@Param("tenantId") UUID tenantId,
                          @Param("supplierId") UUID supplierId,
                          @Param("text") String text);
}