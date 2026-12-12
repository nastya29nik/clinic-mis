package com.clinic.mis.scheduling.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record DoctorScheduleRequest(
        @NotNull(message = "ID врача обязателен")
        Long employeeId,

        @NotNull(message = "ID кабинета обязателен")
        Long roomId,

        @NotNull(message = "День недели обязателен (1=Пн .. 7=Вс)")
        @Min(value = 1, message = "День недели должен быть от 1 до 7")
        @Max(value = 7, message = "День недели должен быть от 1 до 7")
        Integer dayOfWeek,

        @NotNull(message = "Время начала смены обязательно")
        @Schema(type = "string", example = "09:00:00")
        LocalTime startTime,

        @NotNull(message = "Время окончания смены обязательно")
        @Schema(type = "string", example = "15:00:00")
        LocalTime endTime
) {
}
