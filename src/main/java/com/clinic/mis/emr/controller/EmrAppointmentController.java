package com.clinic.mis.emr.controller;

import com.clinic.mis.emr.dto.CancelAppointmentRequestDto;
import com.clinic.mis.emr.service.MedicalRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Управление приёмами (EMR)", description = "Отмена приёмов через хранимую процедуру")
public class EmrAppointmentController {

    private final MedicalRecordService medicalRecordService;

    public EmrAppointmentController(MedicalRecordService medicalRecordService) {
        this.medicalRecordService = medicalRecordService;
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'DOCTOR', 'CHIEF_DOCTOR')")
    @Operation(summary = "Отменить приём (вызов хранимой процедуры cancel_appointment)")
    public ResponseEntity<Void> cancel(
            @PathVariable Long id,
            @RequestBody(required = false) CancelAppointmentRequestDto request) {
        String reason = request != null ? request.reason() : null;
        medicalRecordService.cancelAppointment(id, reason);
        return ResponseEntity.noContent().build();
    }
}