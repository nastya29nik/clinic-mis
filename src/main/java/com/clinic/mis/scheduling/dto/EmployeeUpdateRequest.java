package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.EmployeeRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmployeeUpdateRequest(
        Long specializationId,

        @NotBlank(message = "ФИО сотрудника обязательно")
        @Size(max = 150, message = "ФИО не должно превышать 150 символов")
        String fullName,

        @NotBlank(message = "Телефон обязателен")
        @Size(max = 20, message = "Телефон не должен превышать 20 символов")
        String phone,

        @NotNull(message = "Роль обязательна")
        EmployeeRole role
) {
}
