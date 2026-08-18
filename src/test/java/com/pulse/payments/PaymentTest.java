package com.pulse.payments;

import com.pulse.AbstractIntegrationTest;
import com.pulse.TestDataBuilder;
import com.pulse.orders.api.CreateOrderRequest;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderStatus;
import com.pulse.orders.service.OrderService;
import com.pulse.payments.domain.CashSession;
import com.pulse.payments.domain.PaymentMethod;
import com.pulse.payments.domain.PaymentStatus;
import com.pulse.payments.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pagesat dhe sesioni i arkës.
 *
 * Këtu preken para reale: një gabim do të thotë ose klient i tarifuar
 * dy herë, ose faturë e mbyllur pa u paguar, ose sirtar që s'barazon.
 */
class PaymentTest extends AbstractIntegrationTest {

    @Autowired PaymentService payments;
    @Autowired OrderService orders;
    @Autowired TestDataBuilder builder;

    private TestDataBuilder.Scenario data;
    private Order order;

    @BeforeEach
    void setUp() {
        data = builder.build();
        order = orders.create(data.tenantId(), data.ownerId(), orderRequest("pay-setup"));
    }

    @Test
    @DisplayName("Pagesa e plotë e mbyll porosinë automatikisht")
    void fullPaymentClosesOrder() {
        var result = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, order.getTotal(), null,
                "pay-full", null, null, null, null, null);

        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.CLOSED);
        assertThat(result.order().balanceDue()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Pagesa e pjesshme e lë porosinë të hapur")
    void partialPaymentKeepsOrderOpen() {
        var result = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("5.00"), null,
                "pay-partial", null, null, null, null, null);

        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.OPEN);
        assertThat(result.order().balanceDue())
                .isEqualByComparingTo(order.getTotal().subtract(new BigDecimal("5.00")));
    }

    @Test
    @DisplayName("Bakshishi nuk e mbulon faturën")
    void tipDoesNotCoverTheBill() {
        // Klienti jep 5 për faturën dhe 3 bakshish.
        var result = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("5.00"), new BigDecimal("3.00"),
                "pay-tip", null, null, null, null, null);

        // Fatura mbulohet me 5, jo me 8 — përndryshe një faturë e
        // papaguar plotësisht do të dukej e mbyllur.
        assertThat(result.order().getPaidTotal()).isEqualByComparingTo("5.00");
        assertThat(result.order().getTipTotal()).isEqualByComparingTo("3.00");
        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.OPEN);
    }

    @Test
    @DisplayName("Mbipagesa refuzohet me udhëzim për bakshishin")
    void overpaymentIsRejected() {
        BigDecimal tooMuch = order.getTotal().add(new BigDecimal("10.00"));

        assertThatThrownBy(() -> payments.pay(
                data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, tooMuch, null,
                "pay-over", null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bakshish");
    }

    @Test
    @DisplayName("Pagesa e dytë mbi një faturë të mbyllur refuzohet")
    void payingAClosedOrderIsRejected() {
        payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, order.getTotal(), null,
                "pay-first", null, null, null, null, null);

        assertThatThrownBy(() -> payments.pay(
                data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("1.00"), null,
                "pay-second", null, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("I njëjti idempotencyKey nuk tarifon dy herë")
    void idempotencyPreventsDoubleCharge() {
        var first = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("5.00"), null,
                "pay-idem", null, null, null, null, null);

        // Terminali humbi lidhjen dhe ritenton të njëjtën pagesë.
        var second = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("5.00"), null,
                "pay-idem", null, null, null, null, null);

        assertThat(second.payment().getId()).isEqualTo(first.payment().getId());
        assertThat(second.order().getPaidTotal()).isEqualByComparingTo("5.00");
    }

    @Test
    @DisplayName("Kthimi e zbret të paguarën dhe shënon pagesën")
    void refundReversesPayment() {
        var result = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, order.getTotal(), null,
                "pay-refund", null, null, null, null, null);

        var refunded = payments.refund(result.payment().getId(), data.tenantId(),
                data.ownerId(), null, "Klienti u ankua");

        assertThat(refunded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        Order after = orders.find(order.getId(), data.tenantId());
        assertThat(after.getPaidTotal()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Arka barazon: flot plus pagesat me para në dorë")
    void cashSessionExpectsFloatPlusCash() {
        CashSession session = payments.openSession(data.tenantId(), data.locationId(),
                data.ownerId(), new BigDecimal("200.00"));

        payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("10.00"), new BigDecimal("2.00"),
                "pay-session", null, null, null, null, null);

        CashSession closed = payments.closeSession(session.getId(), data.tenantId(),
                data.ownerId(), new BigDecimal("212.00"), "Mbyllja");

        // 200 flot + 10 pagesë + 2 bakshish = 212
        assertThat(closed.getExpectedAmount()).isEqualByComparingTo("212.00");
        assertThat(closed.getVariance()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Diferenca e arkës ruhet edhe kur sirtari s'përputhet")
    void cashVarianceIsRecorded() {
        CashSession session = payments.openSession(data.tenantId(), data.locationId(),
                data.ownerId(), new BigDecimal("200.00"));

        payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CASH, new BigDecimal("10.00"), null,
                "pay-var", null, null, null, null, null);

        // Numërohen 209.50 ndërsa priten 210 — mungon gjysmë dollari.
        CashSession closed = payments.closeSession(session.getId(), data.tenantId(),
                data.ownerId(), new BigDecimal("209.50"), null);

        // Kjo shifër është kontrolli kryesor kundër humbjeve.
        assertThat(closed.getVariance()).isEqualByComparingTo("-0.50");
    }

    @Test
    @DisplayName("Dy sesione arke të hapura njëkohësisht refuzohen")
    void onlyOneOpenSessionPerLocation() {
        payments.openSession(data.tenantId(), data.locationId(),
                data.ownerId(), new BigDecimal("200.00"));

        assertThatThrownBy(() -> payments.openSession(
                data.tenantId(), data.locationId(),
                data.ownerId(), new BigDecimal("100.00")))
                .isInstanceOf(com.pulse.shared.api.DuplicateResourceException.class);
    }

    @Test
    @DisplayName("Pagesa me kartë ruan vetëm katër shifrat e fundit")
    void cardStoresOnlyLastFour() {
        var result = payments.pay(data.tenantId(), order.getId(), data.ownerId(),
                PaymentMethod.CARD, order.getTotal(), null,
                "pay-card", "stripe", "pi_3abc123", "4242", "VISA", null);

        // Numri i plotë i kartës nuk kalon kurrë nga ky server —
        // kërkesë e PCI DSS, jo zgjedhje dizajni.
        assertThat(result.payment().getCardLast4()).isEqualTo("4242");
        assertThat(result.payment().getCardBrand()).isEqualTo("VISA");
        assertThat(result.payment().getProviderTxnId()).isEqualTo("pi_3abc123");
    }

    private CreateOrderRequest orderRequest(String key) {
        return new CreateOrderRequest(
                null, data.locationId(), null, 2, "DINE_IN",
                key, null, null,
                List.of(new CreateOrderRequest.ItemRequest(
                        data.productId(), data.largeVariantId(),
                        BigDecimal.ONE, null, null, null)));
    }
}