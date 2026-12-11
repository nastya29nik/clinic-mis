package com.clinic.mis.emr.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PatientRequestDto(
        @NotBlank(message = "ФИО обязательно для заполнения")
        @Size(max = 150, message = "ФИО не должно превышать 150 символов")
        String fullName,

        @NotNull(message = "Дата рождения обязательна")
        @Past(message = "Дата рождения должна быть в прошлом")
        LocalDate birthDate,

        @NotBlank(message = "Телефон обязателен")
        @Size(max = 20, message = "Телефон не должен превышать 20 символов")
        String phone,

        @Size(max = 30, message = "Полис не должен превышать 30 символов")
        String insurancePolicy,

        @Size(max = 14, message = "СНИЛС не должен превышать 14 символов")
        String snils
) {}