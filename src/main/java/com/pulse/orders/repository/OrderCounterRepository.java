package com.pulse.orders.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Numërimi i porosive për ditë dhe lokacion.
 *
 * Entiteti nuk ekziston — përdorim query native, sepse na duhet
 * INSERT ... ON CONFLICT me RETURNING: një veprim i vetëm që
 * krijon rreshtin nëse mungon dhe kthen numrin e ri.
 *
 * Alternativa me SELECT + UPDATE do të kërkonte bllokim dhe do të
 * prodhonte konflikte gjatë pikut kur porositë vijnë njëkohësisht.
 */
public interface OrderCounterRepository extends JpaRepository<OrderCounterStub, Long> {

    @Query(value = """
           INSERT INTO order_counters (location_id, business_date, last_number)
           VALUES (:locationId, :businessDate, 1)
           ON CONFLICT (location_id, business_date)
           DO UPDATE SET last_number = order_counters.last_number + 1
           RETURNING last_number
           """, nativeQuery = true)
    long nextNumber(@Param("locationId") UUID locationId,
                    @Param("businessDate") LocalDate businessDate);
}