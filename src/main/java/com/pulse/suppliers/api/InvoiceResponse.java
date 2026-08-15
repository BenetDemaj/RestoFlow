package com.pulse.suppliers.api;

import com.pulse.suppliers.domain.PurchaseInvoice;
import com.pulse.suppliers.domain.PurchaseInvoiceItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        UUID locationId,
        UUID supplierId,
        String supplierName,
        String invoiceNumber,
        LocalDate invoiceDate,
        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal total,
        String status,
        String source,
        String documentUrl,
        UUID confirmedBy,
        OffsetDateTime confirmedAt,
        String note,
        /** Sa rreshta presin ende përputhje njerëzore. */
        long unmatchedCount,
        List<LineResponse> items
) {
    public record LineResponse(
            int lineNo,
            String lineText,
            UUID ingredientId,
            String ingredientName,
            String baseUnit,
            BigDecimal packQuantity,
            BigDecimal baseQuantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal,
            String matchStatus
    ) {
        static LineResponse from(PurchaseInvoiceItem i) {
            return new LineResponse(
                    i.getLineNo(), i.getLineText(),
                    i.getIngredient() == null ? null : i.getIngredient().getId(),
                    i.getIngredient() == null ? null : i.getIngredient().getName(),
                    i.getIngredient() == null ? null : i.getIngredient().getBaseUnit(),
                    i.getPackQuantity(), i.getBaseQuantity(),
                    i.getUnitPrice(), i.getLineTotal(), i.getMatchStatus());
        }
    }

    public static InvoiceResponse from(PurchaseInvoice inv) {
        long unmatched = inv.getItems().stream()
                .filter(i -> !i.isMatched() && !i.isIgnored())
                .count();

        return new InvoiceResponse(
                inv.getId(), inv.getLocationId(),
                inv.getSupplier() == null ? null : inv.getSupplier().getId(),
                inv.getSupplier() == null ? null : inv.getSupplier().getName(),
                inv.getInvoiceNumber(), inv.getInvoiceDate(),
                inv.getSubtotal(), inv.getTaxAmount(), inv.getTotal(),
                inv.getStatus(), inv.getSource(), inv.getDocumentUrl(),
                inv.getConfirmedBy(), inv.getConfirmedAt(), inv.getNote(),
                unmatched,
                inv.getItems().stream().map(LineResponse::from).toList());
    }
}