package com.pulse.kitchen;

import com.pulse.AbstractIntegrationTest;
import com.pulse.TestDataBuilder;
import com.pulse.kitchen.api.KitchenTicket;
import com.pulse.kitchen.service.OutboxDispatcher;
import com.pulse.kitchen.service.OutboxPublisher;
import com.pulse.orders.api.CreateOrderRequest;
import com.pulse.orders.domain.Order;
import com.pulse.orders.repository.OutboxRepository;
import com.pulse.orders.service.OrderService;
import com.pulse.shared.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Rruga e plotë: POS → porosi → outbox → publisher → WebSocket → KDS.
 *
 * PSE EKZISTON KY TEST
 *
 * Ky zinxhir u këput në heshtje për gjashtë ditë. Pas migrimit V14,
 * outbox_events hyri nën Row-Level Security, dhe publisher-i — që nuk ka
 * kërkesë HTTP, pra as kontekst tenanti — filloi të merrte një listë
 * bosh nga claimPending. Asnjë gabim, asnjë log, matësi i backlog-ut
 * fiksuar në zero. Porositë hynin në databazë dhe nuk dilnin kurrë.
 *
 * Prandaj testi thërret publishPending() PIKËRISHT ashtu siç e thërret
 * planifikuesi: pa kontekst tenanti. Nëse dikush një ditë e kthen
 * kontekstin brenda transaksionit — ose shton një tabelë të re pa
 * menduar për RLS — ky test bie, në vend që kuzhina të mbetet bosh.
 */
class OutboxDispatchTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired OutboxPublisher publisher;
    @Autowired OutboxRepository outbox;
    @Autowired TestDataBuilder builder;

    /** Broker-i zëvendësohet: na intereson ÇFARË dërgohet, jo te kush. */
    @MockitoBean SimpMessagingTemplate messaging;

    private TestDataBuilder.Scenario data;

    @BeforeEach
    void setUp() {
        data = builder.build();
    }

    @Test
    @DisplayName("Porosia e dërguar nga POS-i mbërrin te KDS-ja si TICKET_NEW")
    void sentOrderReachesKitchenDisplay() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request("kds-flow"));
        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        // Eventi u shkrua në të njëjtin transaksion me porosinë...
        assertThat(pendingCount(data.tenantId())).isEqualTo(1);

        // ...dhe planifikuesi punon PA kontekst tenanti. Ky është kushti
        // që e zbuloi defektin; pa clear(), testi do të kalonte gënjeshtër.
        TenantContext.clear();
        publisher.publishPending();

        var destination = ArgumentCaptor.forClass(String.class);
        var message = ArgumentCaptor.forClass(OutboxDispatcher.KitchenMessage.class);
        verify(messaging).convertAndSend(destination.capture(), message.capture());

        assertThat(destination.getValue())
                .isEqualTo("/topic/kitchen/" + data.locationId());
        assertThat(message.getValue().type()).isEqualTo("TICKET_NEW");

        KitchenTicket ticket = (KitchenTicket) message.getValue().payload();
        assertThat(ticket.orderId()).isEqualTo(order.getId());
        assertThat(ticket.locationId()).isEqualTo(data.locationId());
        assertThat(ticket.orderNumber()).isEqualTo(order.getOrderNumber());
        assertThat(ticket.items()).hasSize(1);
        assertThat(ticket.items().get(0).status()).isEqualTo("SENT");

        // Eventi u shënua i përpunuar — nuk ridërgohet në ciklin tjetër.
        assertThat(pendingCount(data.tenantId())).isZero();
    }

    @Test
    @DisplayName("Cikli i dytë nuk e ridërgon të njëjtën biletë")
    void processedEventIsNotSentTwice() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request("kds-once"));
        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        TenantContext.clear();
        publisher.publishPending();
        publisher.publishPending();

        verify(messaging).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    @DisplayName("Porosia e padërguar nuk prodhon biletë")
    void openOrderProducesNoTicket() {
        orders.create(data.tenantId(), data.ownerId(), request("kds-open"));

        TenantContext.clear();
        publisher.publishPending();

        verify(messaging, never()).convertAndSend(anyString(), any(Object.class));
        assertThat(pendingCount(data.tenantId())).isZero();
    }

    @Test
    @DisplayName("Secili tenant merr vetëm biletat e veta")
    void eachTenantGetsOnlyItsOwnTickets() {
        TestDataBuilder.Scenario other = builder.build();

        // Çdo porosi krijohet brenda kontekstit të tenantit të vet:
        // build() e lë kontekstin te tenanti i fundit, dhe pa runAs
        // RLS do ta fshihte lokacionin e të parit.
        Order mine = sendFor(data, "kds-a");
        Order theirs = sendFor(other, "kds-b");

        TenantContext.clear();
        publisher.publishPending();

        var destination = ArgumentCaptor.forClass(String.class);
        var message = ArgumentCaptor.forClass(OutboxDispatcher.KitchenMessage.class);
        verify(messaging, atLeastOnce())
                .convertAndSend(destination.capture(), message.capture());

        // Dy bileta, secila te lokacioni i tenantit të vet.
        assertThat(destination.getAllValues()).containsExactlyInAnyOrder(
                "/topic/kitchen/" + data.locationId(),
                "/topic/kitchen/" + other.locationId());

        assertThat(message.getAllValues())
                .extracting(m -> ((KitchenTicket) m.payload()).orderId())
                .containsExactlyInAnyOrder(mine.getId(), theirs.getId());

        // Dhe asnjë biletë te destinacioni i tenantit tjetër: lokacioni
        // brenda biletës duhet të përputhet me temën ku shkoi.
        for (int i = 0; i < destination.getAllValues().size(); i++) {
            KitchenTicket ticket = (KitchenTicket) message.getAllValues().get(i).payload();
            assertThat(destination.getAllValues().get(i))
                    .isEqualTo("/topic/kitchen/" + ticket.locationId());
        }

        assertThat(pendingCount(data.tenantId())).isZero();
        assertThat(pendingCount(other.tenantId())).isZero();
    }

    @Test
    @DisplayName("RLS mbetet në fuqi: pa kontekst, outbox-i nuk lexohet")
    void outboxStaysProtectedByRowLevelSecurity() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request("kds-rls"));
        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        // Pa kontekst tenanti, tabela duhet të mbetet e padukshme.
        // Nëse dikush e heq RLS-në për ta "rregulluar" publisher-in,
        // ky pohim bie i pari.
        TenantContext.clear();
        assertThat(outbox.countPending()).isZero();
        assertThat(outbox.claimPending(50)).isEmpty();

        // Eventi ekziston — thjesht nuk duket pa kontekstin e duhur.
        assertThat(pendingCount(data.tenantId())).isEqualTo(1);
    }

    // ---------------- ndihmëse ----------------

    /** Krijon dhe dërgon një porosi brenda kontekstit të tenantit të dhënë. */
    private Order sendFor(TestDataBuilder.Scenario scenario, String key) {
        return TenantContext.runAs(scenario.tenantId(), () -> {
            Order order = orders.create(scenario.tenantId(), scenario.ownerId(),
                    requestFor(scenario, key));
            orders.sendToKitchen(order.getId(), scenario.tenantId(), scenario.ownerId());
            return order;
        });
    }

    private long pendingCount(UUID tenantId) {
        return TenantContext.runAs(tenantId, () -> outbox.countPending());
    }

    private CreateOrderRequest request(String key) {
        return requestFor(data, key);
    }

    private CreateOrderRequest requestFor(TestDataBuilder.Scenario scenario, String key) {
        return new CreateOrderRequest(
                null, scenario.locationId(), null, 2, "DINE_IN",
                key, null, null,
                List.of(new CreateOrderRequest.ItemRequest(
                        scenario.productId(), scenario.largeVariantId(),
                        BigDecimal.ONE, null, null, null)));
    }
}
