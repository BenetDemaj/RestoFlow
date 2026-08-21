package com.pulse.payments.service;

import com.pulse.orders.domain.Order;
import com.pulse.orders.domain.OrderStatus;
import com.pulse.orders.domain.OutboxEvent;
import com.pulse.orders.repository.OrderRepository;
import com.pulse.orders.repository.OutboxRepository;
import com.pulse.payments.domain.CashSession;
import com.pulse.payments.domain.Payment;
import com.pulse.payments.domain.PaymentMethod;
import com.pulse.payments.domain.PaymentRefund;
import com.pulse.payments.repository.CashSessionRepository;
import com.pulse.payments.repository.PaymentRefundRepository;
import com.pulse.payments.repository.PaymentRepository;
import com.pulse.shared.api.DuplicateResourceException;
import com.pulse.shared.api.ResourceNotFoundException;
import com.pulse.tenants.domain.Tenant;
import com.pulse.tenants.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final PaymentRefundRepository refunds;
    private final CashSessionRepository sessions;
    private final OrderRepository orders;
    private final OutboxRepository outbox;
    private final TenantRepository tenants;

    public PaymentService(PaymentRepository payments, PaymentRefundRepository refunds,
                          CashSessionRepository sessions, OrderRepository orders,
                          OutboxRepository outbox, TenantRepository tenants) {
        this.payments = payments;
        this.refunds = refunds;
        this.sessions = sessions;
        this.orders = orders;
        this.outbox = outbox;
        this.tenants = tenants;
    }

    public record PaymentResult(Payment payment, Order order) { }

    // ---------------- Sesioni i arkës ----------------

    @Transactional
    public CashSession openSession(UUID tenantId, UUID locationId, UUID userId,
                                   BigDecimal openingFloat) {

        if (sessions.findByLocationIdAndStatus(locationId, "OPEN").isPresent()) {
            throw new DuplicateResourceException(
                    "Ky lokacion ka tashmë një sesion arke të hapur");
        }

        Tenant tenant = tenants.getReferenceById(tenantId);
        return sessions.save(new CashSession(tenant, locationId, userId, openingFloat));
    }

    /**
     * Mbyllja e arkës.
     *
     * Sistemi llogarit sa duhet të ketë: floti fillestar plus të gjitha
     * pagesat me para në dorë. Arkëtari numëron sa ka realisht.
     * Diferenca ruhet përgjithmonë — edhe kur është zero, sepse mungesa
     * e një rreshti do të ishte vetë e dyshimtë.
     */
    @Transactional
    public CashSession closeSession(UUID sessionId, UUID tenantId, UUID userId,
                                    BigDecimal countedAmount, String note) {

        CashSession session = sessions.findByIdAndTenantId(sessionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sesioni nuk u gjet: " + sessionId));

        if (!session.isOpen()) {
            throw new IllegalStateException("Sesioni është tashmë i mbyllur");
        }

        /*
         * Porositë e hapura TË KËSAJ DITE e bëjnë barazimin e pakuptimtë:
         * paratë e tyre s'kanë hyrë ende, prandaj çdo diferencë do të
         * dukej si mungesë. Dhe një faturë e harruar e hapur do të
         * humbte përgjithmonë pas mbylljes së ndërrimit.
         *
         * Ditët e kaluara përjashtohen me qëllim: ato janë problem i
         * veçantë — fatura të harruara që duhen pastruar nga menaxheri,
         * jo pengesë për ndërrimin e sotëm.
         */
        LocalDate today = LocalDate.now();

        List<Order> stillOpen = orders.findOpenAtLocation(session.getLocationId())
                .stream()
                .filter(o -> today.equals(o.getBusinessDate()))
                .toList();

        if (!stillOpen.isEmpty()) {
            String numbers = stillOpen.stream()
                    .map(o -> "#" + o.getOrderNumber())
                    .distinct()
                    .collect(Collectors.joining(", "));
            throw new IllegalStateException("Ka fatura të pambyllura: " + numbers);
        }

        BigDecimal cashTaken = payments.cashTotalForSession(sessionId);
        BigDecimal expected = session.getOpeningFloat().add(cashTaken);

        session.close(userId, expected, countedAmount, note);
        return sessions.save(session);
    }

    @Transactional(readOnly = true)
    public Optional<CashSession> openSessionAt(UUID locationId) {
        return sessions.findByLocationIdAndStatus(locationId, "OPEN");
    }

    // ---------------- Pagesat ----------------

    /**
     * REGJISTRIMI I NJË PAGESE.
     *
     * Ky kod NUK e prek bankën. Kur pagesa është me kartë, transaksionin
     * e ka kryer tashmë terminali i certifikuar (Stripe, Square) — ne
     * ruajmë vetëm referencën dhe katër shifrat e fundit. Numri i plotë
     * i kartës nuk kalon kurrë nëpër këtë server; kjo është kërkesë e
     * PCI DSS, jo zgjedhje dizajni.
     *
     * Idempotenca: nëse terminali ritenton pas një ndërprerjeje, kthejmë
     * pagesën ekzistuese. Pa këtë, klienti do të tarifohej dy herë.
     */
    @Transactional
    public PaymentResult pay(UUID tenantId, UUID orderId, UUID userId,
                             PaymentMethod method, BigDecimal amount, BigDecimal tip,
                             String idempotencyKey, String provider, String providerTxnId,
                             String cardLast4, String cardBrand, String note) {

        if (idempotencyKey != null) {
            Optional<Payment> existing = payments.findByTenantIdAndIdempotencyKey(
                    tenantId, idempotencyKey);
            if (existing.isPresent()) {
                Order order = requireOrder(orderId, tenantId);
                return new PaymentResult(existing.get(), order);
            }
        }

        Order order = requireOrder(orderId, tenantId);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalArgumentException("Porosia është e anuluar");
        }

        BigDecimal due = order.balanceDue();
        if (due.signum() <= 0) {
            throw new IllegalArgumentException("Porosia është tashmë e paguar plotësisht");
        }
        if (amount.compareTo(due) > 0) {
            // Mbipagesa duhet të shkojë si bakshish, jo si pagesë —
            // përndryshe raporti i shitjeve do të tregonte më shumë
            // të ardhura sesa u faturua realisht.
            throw new IllegalArgumentException(
                    "Shuma e kalon mbetjen prej " + due + ". Diferencën vendose si bakshish.");
        }

        Tenant tenant = tenants.getReferenceById(tenantId);

        Payment payment = new Payment(tenant, order.getLocationId(), orderId,
                method, amount, tip, userId);
        payment.setIdempotencyKey(idempotencyKey);
        payment.setNote(note);

        if (method == PaymentMethod.CARD) {
            payment.recordCard(provider, providerTxnId, cardLast4, cardBrand);
        }

        /*
         * Paratë në dorë lidhen me sesionin e arkës, që mbyllja e
         * ndërrimit të dijë sa duhet të ketë sirtari.
         *
         * Pa sesion, pagesa do të mbetej jashtë barazimit — dhe sirtari
         * do të tregonte tepricë që askush s'e shpjegon dot. Prandaj
         * refuzohet, jo pranohet në heshtje.
         *
         * Kartat nuk kërkojnë sesion: ato shkojnë te llogaria bankare,
         * jo në sirtar.
         */
        if (method == PaymentMethod.CASH) {
            CashSession open = sessions
                    .findByLocationIdAndStatus(order.getLocationId(), "OPEN")
                    .orElseThrow(() -> new IllegalStateException(
                            "Nuk ka sesion arke të hapur — hapeni para se të "
                                    + "pranoni para në dorë"));
            payment.attachToSession(open.getId());
        }

        Payment saved = payments.save(payment);
        order.applyPayment(amount, tip);

        // Mbyllja automatike kur fatura mbulohet plotësisht.
        if (order.isFullyPaid()) {
            order.close();
            outbox.save(new OutboxEvent(
                    tenantId, "ORDER", order.getId(), "OrderClosed",
                    """
                    {"orderId":"%s","orderNumber":%d,"locationId":"%s","total":"%s"}
                    """.formatted(order.getId(), order.getOrderNumber(),
                            order.getLocationId(), order.getTotal())));
        }

        orders.save(order);
        return new PaymentResult(saved, order);
    }

    /**
     * Kthimi i pagesës.
     *
     * Shkruhet si rresht i ri, kurrë si fshirje — i njëjti parim si
     * stock_movements. Regjistri financiar nuk rishkruhet retroaktivisht.
     */
    @Transactional
    public Payment refund(UUID paymentId, UUID tenantId, UUID userId,
                          BigDecimal amount, String reason) {

        Payment payment = payments.findByIdAndTenantId(paymentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Pagesa nuk u gjet: " + paymentId));

        if (!payment.isCaptured()) {
            throw new IllegalArgumentException("Vetëm pagesat e kryera mund të kthehen");
        }

        BigDecimal refundAmount = amount == null ? payment.getAmount() : amount;
        if (refundAmount.compareTo(payment.getAmount()) > 0) {
            throw new IllegalArgumentException("Kthimi e kalon shumën e pagesës");
        }

        Tenant tenant = tenants.getReferenceById(tenantId);
        refunds.save(new PaymentRefund(tenant, paymentId, refundAmount, reason, userId));

        payment.markRefunded();
        payments.save(payment);

        Order order = requireOrder(payment.getOrderId(), tenantId);
        order.reversePayment(refundAmount, payment.getTipAmount());
        orders.save(order);

        return payment;
    }

    @Transactional(readOnly = true)
    public List<Payment> paymentsFor(UUID orderId) {
        return payments.findByOrderIdOrderByCreatedAt(orderId);
    }

    private Order requireOrder(UUID orderId, UUID tenantId) {
        return orders.findByIdAndTenantId(orderId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Porosia nuk u gjet: " + orderId));
    }
}