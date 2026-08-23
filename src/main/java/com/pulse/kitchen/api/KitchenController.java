package com.pulse.kitchen.api;

import com.pulse.kitchen.service.KitchenService;
import com.pulse.shared.security.CurrentUser;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/kitchen")
public class KitchenController {

    private final KitchenService service;
    private final SimpMessagingTemplate messaging;

    public KitchenController(KitchenService service, SimpMessagingTemplate messaging) {
        this.service = service;
        this.messaging = messaging;
    }

    /** Gjendja fillestare kur ekrani ndizet. Pas kësaj, gjithçka nga WebSocket. */
    @GetMapping("/tickets")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public List<KitchenTicket> tickets(@RequestParam UUID locationId, CurrentUser user) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return service.activeTickets(locationId);
    }

    @PostMapping("/tickets/{orderId}/items/{itemId}/ready")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','KITCHEN')")
    public KitchenTicket markReady(@PathVariable UUID orderId,
                                   @PathVariable UUID itemId,
                                   CurrentUser user) {
        KitchenTicket ticket = service.markItemReady(orderId, itemId, user.tenantId());

        // Njofto menjëherë të gjitha ekranet — përfshirë monitorin e sallës,
        // që kamarieri ta dijë se pjata është gati pa pyetur kuzhinën.
        messaging.convertAndSend("/topic/kitchen/" + ticket.locationId(),
                new com.pulse.kitchen.service.OutboxDispatcher.KitchenMessage(
                        "TICKET_UPDATED", ticket));

        return ticket;
    }
}