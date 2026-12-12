package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.EmployeeRole;

public record EmployeeResponse(
        Long id,
        Long specializationId,
        String specializationName,
        String fullName,
        String login,
        String phone,
        EmployeeRole role,
        Boolean isActive
) {
    public static EmployeeResponse from(Employee entity) {
        return new EmployeeResponse(
                entity.getId(),
                entity.getSpecialization() != null ? entity.getSpecialization().getId() : null,
                entity.getSpecialization() != null ? entity.getSpecialization().getName() : null,
                entity.getFullName(),
                entity.getLogin(),
                entity.getPhone(),
                entity.getRole(),
                entity.getIsActive()
        );
    }
}
