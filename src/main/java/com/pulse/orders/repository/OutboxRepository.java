package com.pulse.orders.repository;

import com.pulse.orders.domain.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Eventet e papërpunuara, të bllokuara për procesorin aktual.
     * SKIP LOCKED: nëse ekzekutohen dy instanca të aplikacionit,
     * secila merr evente të ndryshme pa pritur njëra-tjetrën.
     */
    @Query(value = """
            SELECT * FROM outbox_events
            WHERE processed_at IS NULL
            ORDER BY id
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> claimPending(int limit);
    @Query(value = "SELECT count(*) FROM outbox_events WHERE processed_at IS NULL",
            nativeQuery = true)
    long countPending();
}