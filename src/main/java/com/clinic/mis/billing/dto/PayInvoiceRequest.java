package com.clinic.mis.billing.dto;

import com.clinic.mis.billing.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;

public record PayInvoiceRequest(
        @NotNull(message = "Способ оплаты обязателен")
        PaymentMethod paymentMethod
) {
}
