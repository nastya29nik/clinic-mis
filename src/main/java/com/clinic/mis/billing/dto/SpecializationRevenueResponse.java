package com.clinic.mis.billing.dto;

import java.math.BigDecimal;

public record SpecializationRevenueResponse(
        Long specializationId,
        String specializationName,
        long paidInvoiceCount,
        BigDecimal averageCheck,
        Long serviceRank,
        Long serviceId,
        String serviceName,
        Long serviceQuantity,
        BigDecimal serviceRevenue
) {
}
