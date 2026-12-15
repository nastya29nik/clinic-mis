package com.clinic.mis.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MonthlyRevenueRankResponse(
        LocalDate revenueMonth,
        long paidInvoiceCount,
        BigDecimal totalRevenue,
        long revenueRank
) {
}
