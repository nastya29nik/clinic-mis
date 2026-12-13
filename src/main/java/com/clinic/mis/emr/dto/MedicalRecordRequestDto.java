package com.clinic.mis.emr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MedicalRecordRequestDto(
        @NotNull(message = "ID приёма обязателен")
        Long appointmentId,

        @NotBlank(message = "Жалобы пациента обязательны")
        String complaints,

        String anamnesis,

        @NotBlank(message = "Объективный статус обязателен")
        String objectiveStatus,

        @NotBlank(message = "Диагноз обязателен")
        String diagnosisText,

        String recommendations
) {}