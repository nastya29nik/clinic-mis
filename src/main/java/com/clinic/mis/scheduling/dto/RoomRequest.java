package com.clinic.mis.scheduling.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "Номер кабинета обязателен")
        @Size(max = 10, message = "Номер кабинета не должен превышать 10 символов")
        String roomNumber,

        @NotNull(message = "Этаж обязателен")
        @Min(value = 1, message = "Этаж должен быть не меньше 1")
        Integer floor,

        @NotBlank(message = "Назначение кабинета обязательно")
        @Size(max = 100, message = "Назначение не должно превышать 100 символов")
        String purpose
) {
}
