package com.clinic.mis.billing.dto;

import com.clinic.mis.billing.entity.InvoiceStatus;
import com.clinic.mis.billing.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record InvoiceDetailsResponse(
        Long invoiceId,
        Long appointmentId,
        InvoiceStatus status,
        BigDecimal totalAmount,
        PaymentMethod paymentMethod,
        OffsetDateTime createdAt,
        OffsetDateTime paidAt,
        List<Item> items
) {
    public record Item(
            Long invoiceItemId,
            Long serviceId,
            String serviceName,
            BigDecimal priceAtMoment,
            Integer quantity,
            BigDecimal lineTotal
    ) {
    }
}
