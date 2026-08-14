package com.pulse.payments.api;

import com.pulse.payments.domain.Payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID orderId,
        String method,
        BigDecimal amount,
        BigDecimal tipAmount,
        String status,
        String cardLast4,
        String cardBrand,
        String providerTxnId,
        UUID cashSessionId,
        OffsetDateTime createdAt,
        /** Gjendja e porosisë pas kësaj pagese. */
        BigDecimal orderTotal,
        BigDecimal orderPaid,
        BigDecimal balanceDue,
        String orderStatus
) {
    public static PaymentResponse from(Payment p, com.pulse.orders.domain.Order order) {
        return new PaymentResponse(
                p.getId(), p.getOrderId(), p.getMethod().name(),
                p.getAmount(), p.getTipAmount(), p.getStatus().name(),
                p.getCardLast4(), p.getCardBrand(), p.getProviderTxnId(),
                p.getCashSessionId(), p.getCreatedAt(),
                order.getTotal(), order.getPaidTotal(),
                order.balanceDue(), order.getStatus().name());
    }
}