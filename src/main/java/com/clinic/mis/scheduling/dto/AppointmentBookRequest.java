package com.clinic.mis.scheduling.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record AppointmentBookRequest(
        @NotNull(message = "ID пациента обязателен")
        Long patientId,

        @NotNull(message = "ID врача обязателен")
        Long employeeId,

        @NotNull(message = "Время начала приёма обязательно")
        @Schema(example = "2026-12-16T09:00:00+03:00")
        OffsetDateTime startAt,

        @NotNull(message = "Время окончания приёма обязательно")
        @Schema(example = "2026-12-16T09:30:00+03:00")
        OffsetDateTime endAt
) {
}
