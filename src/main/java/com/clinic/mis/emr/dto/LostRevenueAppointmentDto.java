package com.clinic.mis.emr.dto;

import java.time.OffsetDateTime;

public record LostRevenueAppointmentDto(
        Long appointmentId,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        Long patientId,
        String patientName,
        String patientPhone,
        String doctorName,
        String specializationName,
        boolean hasMedicalRecord
) {}