package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.EmployeeRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmployeeCreateRequest(
        Long specializationId,

        @NotBlank(message = "ФИО сотрудника обязательно")
        @Size(max = 150, message = "ФИО не должно превышать 150 символов")
        String fullName,

        @NotBlank(message = "Логин обязателен")
        @Size(max = 50, message = "Логин не должен превышать 50 символов")
        String login,

        @NotBlank(message = "Пароль обязателен")
        @Size(min = 6, max = 100, message = "Пароль должен быть от 6 до 100 символов")
        String password,

        @NotBlank(message = "Телефон обязателен")
        @Size(max = 20, message = "Телефон не должен превышать 20 символов")
        String phone,

        @NotNull(message = "Роль обязательна")
        EmployeeRole role
) {
}
