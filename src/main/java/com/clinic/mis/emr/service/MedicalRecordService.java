package com.clinic.mis.emr.service;

import com.clinic.mis.billing.service.BillingService;
import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.emr.dto.MedicalRecordRequestDto;
import com.clinic.mis.emr.dto.MedicalRecordResponseDto;
import com.clinic.mis.emr.model.MedicalRecord;
import com.clinic.mis.emr.repository.MedicalRecordRepository;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.entity.Appointment;
import com.clinic.mis.scheduling.repository.AppointmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final AppointmentRepository appointmentRepository;
    private final BillingService billingService;
    private final JdbcTemplate jdbcTemplate;

    public MedicalRecordService(MedicalRecordRepository medicalRecordRepository,
                                AppointmentRepository appointmentRepository,
                                BillingService billingService,
                                JdbcTemplate jdbcTemplate) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.appointmentRepository = appointmentRepository;
        this.billingService = billingService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public MedicalRecordResponseDto createMedicalRecord(MedicalRecordRequestDto dto) {
        Appointment appointment = appointmentRepository.findById(dto.appointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Приём с id=" + dto.appointmentId() + " не найден"));

        if (medicalRecordRepository.existsByAppointmentId(dto.appointmentId())) {
            throw new IllegalStateException("Протокол осмотра для приёма id=" + dto.appointmentId() + " уже существует");
        }

        MedicalRecord record = new MedicalRecord();
        record.setAppointment(appointment);
        record.setComplaints(dto.complaints().trim());
        record.setAnamnesis(dto.anamnesis() != null ? dto.anamnesis().trim() : null);
        record.setObjectiveStatus(dto.objectiveStatus().trim());
        record.setDiagnosisText(dto.diagnosisText().trim());
        record.setRecommendations(dto.recommendations() != null ? dto.recommendations().trim() : null);

        MedicalRecord saved = medicalRecordRepository.saveAndFlush(record);

        Long invoiceId = null;
        if (dto.services() != null) {
            invoiceId = billingService.createInvoiceForAppointment(appointment.getId(), dto.services());
        }

        return MedicalRecordResponseDto.fromEntity(saved, invoiceId);
    }

    @Transactional(readOnly = true)
    public MedicalRecordResponseDto getByAppointmentId(Long appointmentId) {
        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Медкарта для приёма с id=" + appointmentId + " не найдена"));
        return MedicalRecordResponseDto.fromEntity(record);
    }

    @Transactional(readOnly = true)
    public Page<MedicalRecordResponseDto> getByPatientId(Long patientId, Pageable pageable) {
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return medicalRecordRepository.findByAppointmentPatientId(patientId, stable)
                .map(MedicalRecordResponseDto::fromEntity);
    }

    @Transactional
    public void cancelAppointment(Long appointmentId, String reason) {
        jdbcTemplate.update("CALL cancel_appointment(?, ?)", appointmentId, reason);
    }
}