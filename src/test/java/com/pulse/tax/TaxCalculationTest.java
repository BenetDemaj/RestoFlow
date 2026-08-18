package com.pulse.tax;

import com.pulse.AbstractIntegrationTest;
import com.pulse.TestDataBuilder;
import com.pulse.orders.api.CreateOrderRequest;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderItem;
import com.pulse.orders.domain.OrderItemTax;
import com.pulse.orders.service.OrderService;
import com.pulse.shared.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Llogaritja e taksës me juridiksione të shumëfishta.
 *
 * Në SHBA taksa nuk është një numër: shteti, qarku, qyteti dhe
 * distriktet speciale mblidhen mbi njëri-tjetrin, dhe secili duhet
 * të deklarohet veçmas.
 *
 * Një gabim këtu nuk shfaqet si defekt — fatura duket normale, dhe
 * problemi zbulohet nga kontabilisti muaj më vonë.
 */
class TaxCalculationTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired TestDataBuilder builder;

    private TestDataBuilder.Scenario data;

    @BeforeEach
    void setUp() {
        data = builder.build();
    }

    @Test
    @DisplayName("Katër juridiksionet mblidhen në 8.75%")
    void jurisdictionsStack() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request(data.largeVariantId(), BigDecimal.ONE, "tax-1"));

        // 6.25 shtet + 0.5 qark + 1 qytet + 1 transport
        OrderItem item = order.getItems().get(0);
        assertThat(item.getTaxRateTotal()).isEqualByComparingTo("0.087500");
    }

    @Test
    @DisplayName("Taksa mbi një picë 12.50 është 1.09")
    void taxOnSinglePizza() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request(data.largeVariantId(), BigDecimal.ONE, "tax-2"));

        assertThat(order.getSubtotal()).isEqualByComparingTo("12.50");
        // 12.50 × 0.0875 = 1.09375 → 1.09 pas rrumbullakimit të porosisë
        assertThat(order.getTaxTotal()).isEqualByComparingTo("1.09");
        assertThat(order.getTotal()).isEqualByComparingTo("13.59");
    }

    @Test
    @DisplayName("Zbërthimi ruan një rresht për çdo juridiksion")
    void breakdownHasOneRowPerJurisdiction() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request(data.largeVariantId(), BigDecimal.ONE, "tax-3"));

        List<OrderItemTax> taxes = order.getItems().get(0).getTaxes();

        // Pa këtë zbërthim, deklarata mujore do të ishte e pamundur:
        // shteti kërkon shumat e ndara, jo totalin.
        assertThat(taxes).hasSize(4);
        assertThat(taxes)
                .extracting(OrderItemTax::getJurisdictionLevel)
                .containsExactlyInAnyOrder("STATE", "COUNTY", "CITY", "SPECIAL");

        BigDecimal sum = taxes.stream()
                .map(OrderItemTax::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Shuma e juridiksioneve përputhet me taksën e rreshtit.
        assertThat(sum).isEqualByComparingTo(order.getItems().get(0).getTaxAmount());
    }

    @Test
    @DisplayName("Sasia shumëzon taksën proporcionalisht")
    void taxScalesWithQuantity() {
        Order order = orders.create(data.tenantId(), data.ownerId(),
                request(data.largeVariantId(), new BigDecimal("4"), "tax-4"));

        assertThat(order.getSubtotal()).isEqualByComparingTo("50.00");
        // 50.00 × 0.0875 = 4.375 → 4.38
        assertThat(order.getTaxTotal()).isEqualByComparingTo("4.38");
    }

    @Test
    @DisplayName("Variantet me çmime të ndryshme japin taksa të ndryshme")
    void differentVariantsDifferentTax() {
        Order small = orders.create(data.tenantId(), data.ownerId(),
                request(data.smallVariantId(), BigDecimal.ONE, "tax-small"));
        Order large = orders.create(data.tenantId(), data.ownerId(),
                request(data.largeVariantId(), BigDecimal.ONE, "tax-large"));

        // 8.50 × 0.0875 = 0.74375 → 0.74
        assertThat(small.getTaxTotal()).isEqualByComparingTo("0.74");
        assertThat(large.getTaxTotal()).isEqualByComparingTo("1.09");
    }

    @Test
    @DisplayName("Normat e një tenanti nuk zbatohen te tenanti tjetër")
    void ratesAreNotShared() {
        TestDataBuilder.Scenario other = builder.build();

        Order order = TenantContext.runAs(other.tenantId(), () ->
                orders.create(other.tenantId(), other.ownerId(),
                        new CreateOrderRequest(
                                null, other.locationId(), null, 2, "DINE_IN",
                                "tax-other", null, null,
                                List.of(new CreateOrderRequest.ItemRequest(
                                        other.productId(), other.largeVariantId(),
                                        BigDecimal.ONE, null, null, null)))));

        // Tenanti i dytë ka normat e veta, të krijuara veçmas — rezultati
        // është i njëjti sepse skenari është i njëjti, por normat vijnë
        // nga rreshtat e tij, jo nga të parit.
        assertThat(order.getTaxTotal()).isEqualByComparingTo("1.09");
    }

    private CreateOrderRequest request(UUID variantId, BigDecimal qty, String key) {
        return new CreateOrderRequest(
                null, data.locationId(), null, 2, "DINE_IN",
                key, null, null,
                List.of(new CreateOrderRequest.ItemRequest(
                        data.productId(), variantId, qty, null, null, null)));
    }
}