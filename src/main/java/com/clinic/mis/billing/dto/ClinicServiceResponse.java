package com.clinic.mis.billing.dto;

import com.clinic.mis.billing.entity.ClinicService;

import java.math.BigDecimal;

public record ClinicServiceResponse(
        Long id,
        String name,
        String category,
        BigDecimal basePrice,
        String description,
        Boolean isActive
) {
    public static ClinicServiceResponse from(ClinicService entity) {
        return new ClinicServiceResponse(
                entity.getId(),
                entity.getName(),
                entity.getCategory(),
                entity.getBasePrice(),
                entity.getDescription(),
                entity.getIsActive()
        );
    }
}
