package com.clinic.mis.scheduling.dto;

import java.math.BigDecimal;

public record PeakLoadResponse(
        Long specializationId,
        String specializationName,
        Integer dayOfWeek,
        Integer hourOfDay,
        Long totalVisits,
        Long completedVisits,
        Long cancelledVisits,
        BigDecimal shareInSpecializationPercent,
        Integer peakRank
) {
}
