package com.clinic.mis.billing.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record UnpaidInvoiceResponse(
        Long invoiceId,
        Long appointmentId,
        Long patientId,
        String patientName,
        String patientPhone,
        BigDecimal totalAmount,
        OffsetDateTime createdAt
) {
}
