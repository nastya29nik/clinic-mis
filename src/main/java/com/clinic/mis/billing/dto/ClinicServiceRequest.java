package com.clinic.mis.billing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ClinicServiceRequest(
        @NotBlank(message = "Название услуги обязательно")
        @Size(max = 150, message = "Название не должно превышать 150 символов")
        String name,

        @NotBlank(message = "Категория услуги обязательна")
        @Size(max = 50, message = "Категория не должна превышать 50 символов")
        String category,

        @NotNull(message = "Базовая цена обязательна")
        @DecimalMin(value = "0", message = "Базовая цена не может быть отрицательной")
        @Digits(integer = 8, fraction = 2, message = "Допустимо до 8 цифр до запятой и до 2 после")
        BigDecimal basePrice,

        String description,
        Boolean isActive
) {
}
