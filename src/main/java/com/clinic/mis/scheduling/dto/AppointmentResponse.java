package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.Appointment;
import com.clinic.mis.scheduling.entity.AppointmentStatus;

import java.time.OffsetDateTime;

public record AppointmentResponse(
        Long id,
        Long patientId,
        Long employeeId,
        String employeeName,
        Long roomId,
        String roomNumber,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        AppointmentStatus status,
        OffsetDateTime createdAt
) {
    public static AppointmentResponse from(Appointment entity) {
        return new AppointmentResponse(
                entity.getId(),
                entity.getPatientId(),
                entity.getEmployee().getId(),
                entity.getEmployee().getFullName(),
                entity.getRoom().getId(),
                entity.getRoom().getRoomNumber(),
                entity.getStartAt(),
                entity.getEndAt(),
                entity.getStatus(),
                entity.getCreatedAt()
        );
    }
}
