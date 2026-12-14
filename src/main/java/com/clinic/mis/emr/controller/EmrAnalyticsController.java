package com.clinic.mis.emr.controller;

import com.clinic.mis.emr.dto.DoctorDiagnosisStatsDto;
import com.clinic.mis.emr.dto.LostRevenueAppointmentDto;
import com.clinic.mis.emr.dto.PatientVisitHistoryDto;
import com.clinic.mis.emr.service.EmrAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/emr/analytics")
@Tag(name = "Аналитика (EMR)", description = "История визитов пациента, потерянная выручка и статистика диагнозов")
public class EmrAnalyticsController {

    private final EmrAnalyticsService analyticsService;

    public EmrAnalyticsController(EmrAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/patients/{patientId}/visit-history")
    @PreAuthorize("hasAnyRole('DOCTOR', 'CHIEF_DOCTOR', 'ADMIN')")
    @Operation(summary = "История визитов пациента с расчётом дней между приёмами (LAG + ROW_NUMBER)")
    public List<PatientVisitHistoryDto> getPatientVisitHistory(@PathVariable Long patientId) {
        return analyticsService.getPatientVisitHistory(patientId);
    }

    @GetMapping("/lost-revenue")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Потерянная выручка: завершённые приёмы (COMPLETED) без выставленного счёта (NOT EXISTS)")
    public List<LostRevenueAppointmentDto> getLostRevenue() {
        return analyticsService.getLostRevenueAppointments();
    }

    @GetMapping("/diagnosis-stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Статистика диагнозов и повторных обращений по врачам (CTE + GROUP BY + HAVING)")
    public List<DoctorDiagnosisStatsDto> getDiagnosisStats(
            @RequestParam(defaultValue = "2") int minCases) {
        return analyticsService.getDoctorDiagnosisStats(minCases);
    }
}