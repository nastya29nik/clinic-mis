package com.clinic.mis.emr.dto;

import com.clinic.mis.emr.model.Patient;

import java.time.LocalDate;

public record PatientResponseDto(
        Long id,
        String fullName,
        LocalDate birthDate,
        String phone,
        String insurancePolicy,
        String snils
) {
    public static PatientResponseDto fromEntity(Patient patient) {
        return new PatientResponseDto(
                patient.getId(),
                patient.getFullName(),
                patient.getBirthDate(),
                patient.getPhone(),
                patient.getInsurancePolicy(),
                patient.getSnils()
        );
    }
}