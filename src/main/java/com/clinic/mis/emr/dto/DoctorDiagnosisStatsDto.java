package com.clinic.mis.emr.dto;

public record DoctorDiagnosisStatsDto(
        Long employeeId,
        String doctorName,
        String specializationName,
        String diagnosisText,
        Long totalCases,
        Long uniquePatients,
        Long repeatVisitCases
) {}