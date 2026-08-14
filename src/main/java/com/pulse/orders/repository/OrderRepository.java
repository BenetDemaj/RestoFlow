package com.pulse.orders.repository;

import com.pulse.orders.domain.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    Optional<Order> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Order> findByTenantIdAndIdempotencyKey(UUID tenantId, String idempotencyKey);

    /**
     * Vetëm artikujt, pa modifikuesit.
     *
     * Hibernate nuk lejon JOIN FETCH mbi dy koleksione njëherësh —
     * produkti kartezian do t'i shumëfishonte rreshtat pa kontroll.
     * Prandaj modifikuesit vijnë me një query të dytë (fetchModifiers),
     * dhe Hibernate i bashkon vetë brenda sesionit.
     *
     * Dy query fikse, pavarësisht sa artikuj ka porosia.
     */
    @Query("""
           select distinct o from Order o
           left join fetch o.items
           where o.id = :id and o.tenant.id = :tenantId
           """)
    Optional<Order> findByIdWithItems(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    @Query("""
           select distinct o from Order o
           left join fetch o.items
           where o.locationId = :locationId
             and o.status not in (com.pulse.orders.domain.OrderStatus.CLOSED,
                                  com.pulse.orders.domain.OrderStatus.CANCELLED)
           order by o.openedAt desc
           """)
    List<Order> findOpenAtLocation(@Param("locationId") UUID locationId);

    /**
     * Query-ja e dytë: mbush modifikuesit e artikujve tashmë të ngarkuar.
     * Rezultati injorohet — qëllimi është që Hibernate t'i vendosë
     * në sesion, prej nga i merr entiteti kur i kërkohen.
     */
    @Query("""
           select distinct i from OrderItem i
           left join fetch i.modifiers
           where i.order.id in :orderIds
           """)
    List<Object> fetchModifiers(@Param("orderIds") Collection<UUID> orderIds);

    List<Order> findByLocationIdAndBusinessDateOrderByOrderNumber(
            UUID locationId, LocalDate businessDate);

    /**
     * Porositë që janë në kuzhinë tani. Indeksi ix_orders_open e mbulon.
     */
    @Query("""
           select distinct o from Order o
           left join fetch o.items
           where o.locationId = :locationId
             and o.status in (com.pulse.orders.domain.OrderStatus.SENT,
                              com.pulse.orders.domain.OrderStatus.PREPARING,
                              com.pulse.orders.domain.OrderStatus.READY)
           order by o.sentAt
           """)
    List<Order> findSentAtLocation(@Param("locationId") UUID locationId);
}