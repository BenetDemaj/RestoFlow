package com.pulse.suppliers.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreateInvoiceRequest(

        @NotNull(message = "Lokacioni është i detyrueshëm")
        UUID locationId,

        UUID supplierId,

        @Size(max = 80) String invoiceNumber,
        LocalDate invoiceDate,

        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal total,

        /** MANUAL, OCR, API, BARCODE */
        @Size(max = 20) String source,

        /** Foto e faturës në S3 — vetëm referenca. */
        String documentUrl,

        /** Përgjigjja e papërpunuar e OCR-së, që rreshtat të ripërpunohen. */
        String ocrRaw,

        String note,

        @NotEmpty(message = "Fatura duhet të ketë së paku një rresht")
        @Valid
        List<InvoiceLineRequest> items
) {
    public record InvoiceLineRequest(
            @Size(max = 300) String lineText,
            @Positive BigDecimal packQuantity,
            BigDecimal lineTotal
    ) { }
}