package com.clinic.mis.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CumulativeRevenueResponse(
        LocalDate revenueMonth,
        long paidInvoiceCount,
        BigDecimal totalRevenue,
        BigDecimal cumulativeRevenue
) {
}
