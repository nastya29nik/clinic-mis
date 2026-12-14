package com.clinic.mis.emr.dto;

import java.time.OffsetDateTime;

public record PatientVisitHistoryDto(
        Long visitNumber,
        Long appointmentId,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String status,
        String doctorName,
        String specializationName,
        String diagnosisText,
        OffsetDateTime previousVisitAt,
        Integer daysSincePreviousVisit
) {}