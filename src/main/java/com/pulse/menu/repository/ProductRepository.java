package com.pulse.menu.repository;

import com.pulse.menu.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByIdAndTenantId(UUID id, UUID tenantId);

    /**
     * Menuja e plotë me NJË query.
     *
     * Kjo është query-ja më e nxehtë e sistemit — terminali e thërret
     * sa herë hapet. Pa JOIN FETCH mbi variants, 300 produkte do të
     * bënin 301 query.
     *
     * DISTINCT sepse JOIN-i me variantet shumëfishon rreshtat e produktit.
     */
    @Query("""
           select distinct p from Product p
           left join fetch p.variants v
           left join fetch p.category c
           where p.tenant.id = :tenantId and p.active = true
           order by p.sortOrder, p.name
           """)
    List<Product> findMenuByTenant(@Param("tenantId") UUID tenantId);

    boolean existsByTenantIdAndSku(UUID tenantId, String sku);
}