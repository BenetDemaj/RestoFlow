package com.pulse.kitchen.service;

import com.pulse.kitchen.api.KitchenTicket;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderItem;
import com.pulse.orders.domain.OrderItemModifier;
import com.pulse.orders.domain.OrderItemStatus;
import com.pulse.orders.repository.OrderRepository;
import com.pulse.shared.api.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class KitchenService {

    private final OrderRepository orders;

    public KitchenService(OrderRepository orders) {
        this.orders = orders;
    }

    /**
     * Biletat aktive të një kuzhine.
     *
     * Ekrani e thërret NJË herë kur hapet; pas kësaj gjithçka vjen
     * përmes WebSocket. Pa këtë, një ekran i sapondezur do të ishte
     * bosh derisa të vinte porosia e parë e re.
     */
    @Transactional(readOnly = true)
    public List<KitchenTicket> activeTickets(UUID locationId) {
        List<Order> found = orders.findSentAtLocation(locationId);
        if (found.isEmpty()) {
            return List.of();
        }
        orders.fetchModifiers(found.stream().map(Order::getId).toList());

        return found.stream().map(this::toTicket).toList();
    }

    @Transactional(readOnly = true)
    public KitchenTicket ticketFor(UUID orderId, UUID tenantId) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        orders.fetchModifiers(List.of(order.getId()));
        return toTicket(order);
    }

    /** Kuzhinieri shtyp "gati" mbi një artikull. */
    @Transactional
    public KitchenTicket markItemReady(UUID orderId, UUID itemId, UUID tenantId) {
        Order order = orders.findByIdWithItems(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
        orders.fetchModifiers(List.of(order.getId()));

        OrderItem item = order.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Artikulli nuk u gjet: " + itemId));

        item.markReady();
        orders.save(order);

        return toTicket(order);
    }

    private KitchenTicket toTicket(Order order) {
        long waiting = order.getSentAt() == null
                ? 0
                : Duration.between(order.getSentAt(), OffsetDateTime.now()).toSeconds();

        List<KitchenTicket.TicketItem> items = order.getItems().stream()
                .filter(i -> i.getStatus() == OrderItemStatus.SENT
                        || i.getStatus() == OrderItemStatus.PREPARING
                        || i.getStatus() == OrderItemStatus.READY)
                .map(i -> new KitchenTicket.TicketItem(
                        i.getId(),
                        i.getProductName(),
                        i.getVariantName(),
                        i.getQuantity(),
                        i.getStatus().name(),
                        i.getNote(),
                        i.getModifiers().stream()
                                .map(OrderItemModifier::getModifierName)
                                .toList()))
                .toList();

        return new KitchenTicket(
                order.getId(), order.getOrderNumber(), order.getOrderType(),
                order.getTableId(), order.getLocationId(), order.getSentAt(),
                waiting, items);
    }
}