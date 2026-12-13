package com.clinic.mis.emr.controller;

import com.clinic.mis.emr.dto.MedicalRecordRequestDto;
import com.clinic.mis.emr.dto.MedicalRecordResponseDto;
import com.clinic.mis.emr.service.MedicalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medical-records")
@Tag(name = "Медкарты (EMR)", description = "Проведение приёма и ведение протоколов осмотра")
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;

    public MedicalRecordController(MedicalRecordService medicalRecordService) {
        this.medicalRecordService = medicalRecordService;
    }

    @PostMapping
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Провести приём и создать медкарту (только DOCTOR)")
    public ResponseEntity<MedicalRecordResponseDto> create(@Valid @RequestBody MedicalRecordRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(medicalRecordService.createMedicalRecord(request));
    }

    @GetMapping("/appointment/{appointmentId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'CHIEF_DOCTOR', 'ADMIN')")
    @Operation(summary = "Получить медкарту по ID приёма")
    public MedicalRecordResponseDto getByAppointment(@PathVariable Long appointmentId) {
        return medicalRecordService.getByAppointmentId(appointmentId);
    }

    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasAnyRole('DOCTOR', 'CHIEF_DOCTOR', 'ADMIN')")
    @Operation(summary = "История медкарт пациента с пагинацией")
    public Page<MedicalRecordResponseDto> getByPatient(
            @PathVariable Long patientId,
            @ParameterObject @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return medicalRecordService.getByPatientId(patientId, pageable);
    }
}