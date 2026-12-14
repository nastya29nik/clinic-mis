package com.clinic.mis.scheduling.dto;

import java.math.BigDecimal;

public record RoomUtilizationResponse(
        Long roomId,
        String roomNumber,
        Integer floor,
        String purpose,
        Boolean isActive,
        Long plannedMinutes,
        Long bookedMinutes,
        Long totalAppointments,
        Long cancelledAppointments,
        BigDecimal utilizationPercent,
        BigDecimal cancellationRatePercent
) {
}