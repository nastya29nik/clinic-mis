package com.clinic.mis.scheduling.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpecializationRequest(
        @NotBlank(message = "Название специализации обязательно")
        @Size(max = 100, message = "Название не должно превышать 100 символов")
        String name,

        String description
) {
}
