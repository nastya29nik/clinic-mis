package com.clinic.mis.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MonthlyRevenueResponse(
        LocalDate revenueMonth,
        long paidInvoiceCount,
        BigDecimal totalRevenue
) {
}
