package com.pulse.payments.api;

import com.pulse.payments.service.PaymentService;
import com.pulse.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    // ---------------- Pagesat ----------------

    @PostMapping("/orders/{orderId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER','WAITER')")
    public PaymentResponse pay(@PathVariable UUID orderId,
                               @Valid @RequestBody CreatePaymentRequest request,
                               CurrentUser user) {
        var result = service.pay(
                user.tenantId(), orderId, user.userId(),
                request.method(), request.amount(), request.tipAmount(),
                request.idempotencyKey(), request.provider(), request.providerTxnId(),
                request.cardLast4(), request.cardBrand(), request.note());

        return PaymentResponse.from(result.payment(), result.order());
    }

    @GetMapping("/orders/{orderId}/payments")
    public List<PaymentResponse> paymentsFor(@PathVariable UUID orderId, CurrentUser user) {
        var order = service.paymentsFor(orderId);
        return order.stream()
                .map(p -> new PaymentResponse(
                        p.getId(), p.getOrderId(), p.getMethod().name(),
                        p.getAmount(), p.getTipAmount(), p.getStatus().name(),
                        p.getCardLast4(), p.getCardBrand(), p.getProviderTxnId(),
                        p.getCashSessionId(), p.getCreatedAt(),
                        null, null, null, null))
                .toList();
    }

    /** Kthimi kërkon rol menaxherial — është pikë e njohur abuzimi. */
    @PostMapping("/payments/{paymentId}/refund")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER')")
    public void refund(@PathVariable UUID paymentId,
                       @Valid @RequestBody RefundRequest request,
                       CurrentUser user) {
        service.refund(paymentId, user.tenantId(), user.userId(),
                request.amount(), request.reason());
    }

    // ---------------- Sesioni i arkës ----------------

    @PostMapping("/cash-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER')")
    public CashSessionResponse open(@Valid @RequestBody OpenSessionRequest request,
                                    CurrentUser user) {
        if (!user.canAccessLocation(request.locationId())) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return CashSessionResponse.from(service.openSession(
                user.tenantId(), request.locationId(), user.userId(),
                request.openingFloat()));
    }

    @PostMapping("/cash-sessions/{id}/close")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER')")
    public CashSessionResponse close(@PathVariable UUID id,
                                     @Valid @RequestBody CloseSessionRequest request,
                                     CurrentUser user) {
        return CashSessionResponse.from(service.closeSession(
                id, user.tenantId(), user.userId(),
                request.countedAmount(), request.note()));
    }

    @GetMapping("/cash-sessions/current")
    @PreAuthorize("hasAnyRole('OWNER','MANAGER','CASHIER')")
    public CashSessionResponse current(@RequestParam UUID locationId, CurrentUser user) {
        if (!user.canAccessLocation(locationId)) {
            throw new AccessDeniedException("Nuk keni qasje te ky lokacion");
        }
        return service.openSessionAt(locationId)
                .map(CashSessionResponse::from)
                .orElse(null);
    }
}