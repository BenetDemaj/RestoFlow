package com.pulse.kitchen.service;

import com.pulse.orders.domain.OutboxEvent;
import com.pulse.orders.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Përpunon eventet e NJË tenanti të vetëm dhe i shtyn te ekranet.
 *
 * PSE BEAN I VEÇANTË NGA OutboxPublisher
 *
 * @Transactional zbatohet nga një proxy rreth bean-it. Një thirrje nga
 * një metodë e së njëjtës klasë nuk kalon nga proxy-ja — transaksioni
 * nuk do të fillonte kurrë, dhe rregullimi do të dukej i bërë pa qenë.
 *
 * PSE KONTEKSTI I TENANTIT VENDOSET NGA THIRRËSI
 *
 * Kjo është e gjithë poenta e rregullimit. Lidhja me databazën merret
 * kur nis transaksioni, dhe TenantAwareDataSource e lexon kontekstin
 * pikërisht në atë çast. Nëse do ta vendosnim brenda kësaj metode —
 * ashtu siç ishte më parë, me runAs rreth dërgimit — lidhja do të ishte
 * marrë tashmë me `app.tenant_id` bosh: RLS do të kthente zero rreshta
 * te claimPending dhe do ta bllokonte leximin e porosisë te ticketFor.
 * Pa asnjë gabim. Thjesht heshtje, dhe biletat mbeten në tavolinë.
 */
@Component
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private static final int BATCH_SIZE = 50;

    private final OutboxRepository outbox;
    private final SimpMessagingTemplate messaging;
    private final KitchenService kitchen;

    public OutboxDispatcher(OutboxRepository outbox, SimpMessagingTemplate messaging,
                            KitchenService kitchen) {
        this.outbox = outbox;
        this.messaging = messaging;
        this.kitchen = kitchen;
    }

    /**
     * Kthen sa evente ishin në pritje kur nisi ky cikël — matja e vërtetë
     * e ngarkesës. Numërohet PARA se të përpunohet grupi, sepse pas tij
     * numri i mbetur s'thotë asgjë për sa u desh të bëhej.
     *
     * Kërkon që TenantContext të jetë vendosur nga thirrësi.
     */
    @Transactional
    public long publishForTenant(UUID tenantId) {
        long backlog = outbox.countPending();

        if (backlog == 0) {
            return 0;
        }

        List<OutboxEvent> pending = outbox.claimPending(BATCH_SIZE);

        for (OutboxEvent event : pending) {
            try {
                dispatch(event);
                event.markProcessed();
            } catch (Exception e) {
                // Nuk e shënojmë si të përpunuar — do të riprovohet.
                event.recordFailure(e.getMessage());
                log.warn("Eventi {} i tenantit {} dështoi: {}",
                        event.getId(), tenantId, e.getMessage());
            }
            outbox.save(event);
        }

        return backlog;
    }

    private void dispatch(OutboxEvent event) {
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
    }

    private void send(UUID locationId, String type, Object payload) {
        messaging.convertAndSend(
                "/topic/kitchen/" + locationId,
                new KitchenMessage(type, payload));
    }

    /** Zarfi që merr ekrani: lloji plus të dhënat. */
    public record KitchenMessage(String type, Object payload) { }
}
