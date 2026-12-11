package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.Specialization;

public record SpecializationResponse(
        Long id,
        String name,
        String description
) {
    public static SpecializationResponse from(Specialization entity) {
        return new SpecializationResponse(entity.getId(), entity.getName(), entity.getDescription());
    }
}