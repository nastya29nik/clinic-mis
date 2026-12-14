package com.clinic.mis.emr.dto;

import com.clinic.mis.emr.model.MedicalRecord;
import java.time.OffsetDateTime;

public record MedicalRecordResponseDto(
        Long id,
        Long appointmentId,
        Long patientId,
        Long invoiceId,
        String complaints,
        String anamnesis,
        String objectiveStatus,
        String diagnosisText,
        String recommendations,
        OffsetDateTime createdAt
) {
    public static MedicalRecordResponseDto fromEntity(MedicalRecord record) {
        return fromEntity(record, null);
    }

    public static MedicalRecordResponseDto fromEntity(MedicalRecord record, Long invoiceId) {
        return new MedicalRecordResponseDto(
                record.getId(),
                record.getAppointment().getId(),
                record.getAppointment().getPatientId(),
                invoiceId,
                record.getComplaints(),
                record.getAnamnesis(),
                record.getObjectiveStatus(),
                record.getDiagnosisText(),
                record.getRecommendations(),
                record.getCreatedAt()
        );
    }
}