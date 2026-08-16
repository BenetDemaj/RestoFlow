package com.pulse.kitchen.service;

import com.pulse.orders.domain.OutboxEvent;
import com.pulse.orders.repository.OutboxRepository;
import com.pulse.shared.metrics.PulseMetrics;
import com.pulse.shared.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Lexon eventet nga outbox dhe i shtyn te ekranet përmes WebSocket.
 *
 * Pse outbox dhe jo dërgim direkt nga OrderService:
 *
 * Eventi shkruhet në TË NJËJTIN transaksion me porosinë. Nëse serveri
 * bie mes ruajtjes dhe dërgimit, eventi mbetet në tabelë dhe dërgohet
 * kur serveri kthehet. Me dërgim direkt, ajo porosi do të humbte
 * rrugën për në kuzhinë pa e vënë re askush.
 *
 * 500ms është kompromisi: mjaftueshëm shpejt sa kuzhinieri ta ndjejë
 * si të menjëhershme, mjaftueshëm rrallë sa të mos ngarkojë databazën.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 50;

    private final OutboxRepository outbox;
    private final SimpMessagingTemplate messaging;
    private final KitchenService kitchen;
    private final PulseMetrics metrics;

    public OutboxPublisher(OutboxRepository outbox, SimpMessagingTemplate messaging,
                           KitchenService kitchen, PulseMetrics metrics) {
        this.outbox = outbox;
        this.messaging = messaging;
        this.kitchen = kitchen;
        this.metrics = metrics;
    }

    @Scheduled(fixedDelay = 500)
    @Transactional
    public void publishPending() {
        List<OutboxEvent> pending = outbox.claimPending(BATCH_SIZE);

        // Nëse kjo rri gjithmonë te kufiri i grupit, publisher-i s'po
        // mban ritmin — dhe kuzhina po merr porositë me vonesë.
        metrics.setOutboxBacklog(pending.size());

        if (pending.isEmpty()) {
            return;
        }

        for (OutboxEvent event : pending) {
            try {
                dispatch(event);
                event.markProcessed();
            } catch (Exception e) {
                // Nuk e shënojmë si të përpunuar — do të riprovohet.
                event.recordFailure(e.getMessage());
                log.warn("Eventi {} dështoi: {}", event.getId(), e.getMessage());
            }
            outbox.save(event);
        }
    }

    /**
     * Procesi i planifikuar s'ka kërkesë HTTP, pra as kontekst tenanti.
     * Pa runAs, RLS do t'i bllokonte leximet e porosive dhe çdo event
     * do të dështonte pa asnjë arsye të dukshme.
     */
    private void dispatch(OutboxEvent event) {
        TenantContext.runAs(event.getTenantId(), () -> {
            switch (event.getEventType()) {
                case "OrderSent" -> {
                    var ticket = kitchen.ticketFor(event.getAggregateId(),
                            event.getTenantId());
                    send(ticket.locationId(), "TICKET_NEW", ticket);
                }
                case "OrderCancelled" -> {
                    var ticket = kitchen.ticketFor(event.getAggregateId(),
                            event.getTenantId());
                    send(ticket.locationId(), "TICKET_CANCELLED", event.getAggregateId());
                }
                case "OrderClosed" -> {
                    var ticket = kitchen.ticketFor(event.getAggregateId(),
                            event.getTenantId());
                    send(ticket.locationId(), "TICKET_CLOSED", event.getAggregateId());
                }
                default -> log.debug("Event i panjohur: {}", event.getEventType());
            }
        });
    }

    private void send(UUID locationId, String type, Object payload) {
        messaging.convertAndSend(
                "/topic/kitchen/" + locationId,
                new KitchenMessage(type, payload));
    }

    /** Zarfi që merr ekrani: lloji plus të dhënat. */
    public record KitchenMessage(String type, Object payload) { }
}