package com.clinic.mis.scheduling.dto;

import java.time.OffsetDateTime;

public record AvailableSlotResponse(
        Long employeeId,
        String employeeName,
        Long specializationId,
        String specializationName,
        Long roomId,
        String roomNumber,
        OffsetDateTime slotStart,
        OffsetDateTime slotEnd
) {
}
