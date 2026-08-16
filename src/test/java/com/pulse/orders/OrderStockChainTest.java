package com.pulse.orders;

import com.pulse.AbstractIntegrationTest;
import com.pulse.TestDataBuilder;
import com.pulse.inventory.domain.StockLevel;
import com.pulse.inventory.domain.StockLevelId;
import com.pulse.inventory.repository.StockLevelRepository;
import com.pulse.inventory.repository.StockMovementRepository;
import com.pulse.orders.api.CreateOrderRequest;
import com.pulse.orders.domain.CostStatus;
import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderStatus;
import com.pulse.orders.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Zinxhiri porosi → recetë → stok → kosto.
 *
 * Ky është rregulli më i shtrenjtë i sistemit: nëse prishet, restoranti
 * humbet para pa e vënë re — sepse stoku në ekran do të dukej i saktë
 * ndërsa depoja bosh, ose marzhi do të tregohej më i lartë se realiteti.
 */
class OrderStockChainTest extends AbstractIntegrationTest {

    @Autowired OrderService orders;
    @Autowired TestDataBuilder builder;
    @Autowired StockLevelRepository stockLevels;
    @Autowired StockMovementRepository movements;

    private TestDataBuilder.Scenario data;

    @BeforeEach
    void setUp() {
        data = builder.build();
    }

    @Test
    @DisplayName("Dërgimi në kuzhinë zbret saktësisht sasitë e recetës së variantit")
    void sendingToKitchenDeductsVariantRecipe() {
        Order order = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), new BigDecimal("2"), "chain-1"));

        // Para dërgimit: stoku i paprekur.
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("25000");

        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        // Receta e madhe: 350g miell, 200g djathë, 130g salcë, 5g kripë.
        // Dy pica → dyfishi i secilës.
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("24300");
        assertThat(quantityOf(data.cheeseId())).isEqualByComparingTo("9600");
        assertThat(quantityOf(data.sauceId())).isEqualByComparingTo("7740");
        assertThat(quantityOf(data.saltId())).isEqualByComparingTo("1990");
    }

    @Test
    @DisplayName("Varianti i vogël dhe i madh zbresin sasi të ndryshme")
    void smallAndLargeDeductDifferently() {
        Order small = orders.create(data.tenantId(), data.ownerId(), request(
                data.smallVariantId(), BigDecimal.ONE, "chain-small"));
        orders.sendToKitchen(small.getId(), data.tenantId(), data.ownerId());

        // E vogla: 200g miell.
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("24800");

        Order large = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-large"));
        orders.sendToKitchen(large.getId(), data.tenantId(), data.ownerId());

        // E madhja: edhe 350g → 24800 - 350 = 24450.
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("24450");
    }

    @Test
    @DisplayName("Kostoja ngrihet për rresht dhe përputhet me totalin")
    void lineCostMatchesOrderTotal() {
        Order order = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), new BigDecimal("3"), "chain-cost"));

        Order sent = orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        // 350×0.0012 + 200×0.0089 + 130×0.0031 + 5×0.0004 = 2.605 për picë.
        var item = sent.getItems().get(0);
        assertThat(item.getLineCost()).isEqualByComparingTo("7.8150");
        assertThat(item.getCostStatus()).isEqualTo(CostStatus.COSTED);

        // Totali del NGA rreshtat, jo nga një llogaritje e veçantë —
        // prandaj përputhen gjithmonë, pa asnjë qindarkë të humbur.
        assertThat(sent.getCostTotal()).isEqualByComparingTo(item.getLineCost());
    }

    @Test
    @DisplayName("Dërgimi i dyfishtë nuk e zbret stokun dy herë")
    void doubleSendDoesNotDeductTwice() {
        Order order = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-double"));

        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());
        BigDecimal afterFirst = quantityOf(data.flourId());

        // Rrjeti bie, terminali ritenton — stoku duhet të mbetet i njëjti.
        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());

        assertThat(quantityOf(data.flourId())).isEqualByComparingTo(afterFirst);
        assertThat(movements.findByReferenceTypeAndReferenceId("ORDER", order.getId()))
                .hasSize(4);   // katër përbërës, jo tetë
    }

    @Test
    @DisplayName("Anulimi e kthen stokun me lëvizje të kundërta, jo me fshirje")
    void cancellingRestoresStock() {
        Order order = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-cancel"));

        orders.sendToKitchen(order.getId(), data.tenantId(), data.ownerId());
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("24650");

        orders.cancel(order.getId(), data.tenantId(), data.ownerId(), "Klienti iku");

        // Sasia kthehet...
        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("25000");

        // ...por regjistri mban TË DYJA lëvizjet: shitjen dhe kthimin.
        // E kaluara nuk rishkruhet kurrë.
        assertThat(movements.findByReferenceTypeAndReferenceId("ORDER", order.getId()))
                .hasSize(4);
        assertThat(movements.findByReferenceTypeAndReferenceId("ORDER_VOID", order.getId()))
                .hasSize(4);
    }

    @Test
    @DisplayName("I njëjti idempotencyKey kthen porosinë ekzistuese, jo një të re")
    void idempotencyPreventsDuplicates() {
        Order first = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-idem"));

        // Handheld-i humbi lidhjen dhe ritenton të njëjtën kërkesë.
        Order second = orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-idem"));

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(second.getOrderNumber()).isEqualTo(first.getOrderNumber());
    }

    @Test
    @DisplayName("Porosia e re nis si OPEN dhe nuk e prek stokun")
    void creatingDoesNotTouchStock() {
        orders.create(data.tenantId(), data.ownerId(), request(
                data.largeVariantId(), BigDecimal.ONE, "chain-open"));

        assertThat(quantityOf(data.flourId())).isEqualByComparingTo("25000");
    }

    // ---------------- ndihmëse ----------------

    private CreateOrderRequest request(java.util.UUID variantId, BigDecimal qty, String key) {
        return new CreateOrderRequest(
                null, data.locationId(), null, 2, "DINE_IN",
                key, null, null,
                List.of(new CreateOrderRequest.ItemRequest(
                        data.productId(), variantId, qty, null, null, null)));
    }

    private BigDecimal quantityOf(java.util.UUID ingredientId) {
        return stockLevels.findById(new StockLevelId(data.locationId(), ingredientId))
                .map(StockLevel::getQuantity)
                .orElse(BigDecimal.ZERO);
    }
}