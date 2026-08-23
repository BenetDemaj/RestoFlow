package com.pulse.shared.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Metrikat e biznesit, jo vetëm ato teknike.
 *
 * CPU dhe memoria të thonë nëse serveri është i shëndetshëm. Këto të
 * thonë nëse RESTORANTI është i shëndetshëm — dhe ato janë të dhënat
 * që zbulojnë problemet e vërteta: porosi që ngecin, stok që del
 * negativ, kosto që s'llogaritet dot.
 *
 * Asnjë etiketë me tenantId ose ID entiteti: ato do të prodhonin një
 * seri kohore për çdo restorant e për çdo porosi.
 */
@Component
public class PulseMetrics {

    private final Timer orderSendTimer;
    private final Timer stockDeductTimer;
    private final Counter ordersCreated;
    private final Counter ordersCancelled;
    private final Counter stockWentNegative;
    private final Counter costUnknown;
    private final AtomicInteger outboxBacklog = new AtomicInteger();

    public PulseMetrics(MeterRegistry registry) {

        // Rruga e nxehtë: nga shtypja e "dërgo" deri te eventi i shkruar.
        // Objektivi ynë ishte nën 300ms.
        this.orderSendTimer = Timer.builder("pulse.order.send")
                .description("Koha nga dërgimi i porosisë deri te eventi për KDS")
                .register(registry);

        this.stockDeductTimer = Timer.builder("pulse.stock.deduct")
                .description("Koha e zbritjes së stokut sipas recetave")
                .register(registry);

        this.ordersCreated = Counter.builder("pulse.orders.created")
                .description("Porosi të krijuara")
                .register(registry);

        this.ordersCancelled = Counter.builder("pulse.orders.cancelled")
                .description("Porosi të anuluara")
                .register(registry);

        // Stoku negativ lejohet me qëllim — bllokimi i porosisë do të
        // ishte më i kushtueshëm. Por një rritje e shpejtë do të thotë
        // se recetat ose pranimi i mallit kanë problem.
        this.stockWentNegative = Counter.builder("pulse.stock.negative")
                .description("Herë që një përbërës ra nën zero")
                .register(registry);

        // Produkte pa recetë: marzhi i raportuar është i pjesshëm.
        this.costUnknown = Counter.builder("pulse.cost.unknown")
                .description("Rreshta porosie pa recetë")
                .register(registry);

        // Nëse kjo rritet vazhdimisht, publisher-i s'po mban ritmin
        // dhe kuzhina po merr porositë me vonesë.
        registry.gauge("pulse.outbox.backlog", outboxBacklog);
    }

    public <T> T timeOrderSend(java.util.function.Supplier<T> action) {
        return orderSendTimer.record(action);
    }

    public <T> T timeStockDeduct(java.util.function.Supplier<T> action) {
        return stockDeductTimer.record(action);
    }

    public void orderCreated() { ordersCreated.increment(); }
    public void orderCancelled() { ordersCancelled.increment(); }
    public void costUnknown() { costUnknown.increment(); }

    public void checkNegative(BigDecimal quantityAfter) {
        if (quantityAfter != null && quantityAfter.signum() < 0) {
            stockWentNegative.increment();
        }
    }

    /**
     * Backlog-u i outbox-it: sa evente presin, të mbledhura nga të
     * gjithë tenant-ët. Numërohet brenda kontekstit të secilit, sepse
     * RLS e bën numërimin pa kontekst gjithmonë zero — dhe një matës
     * që tregon zero kur puna është grumbulluar është më keq se asnjë.
     */
    public void setOutboxBacklog(long pending) {
        outboxBacklog.set((int) Math.min(pending, Integer.MAX_VALUE));
    }
}