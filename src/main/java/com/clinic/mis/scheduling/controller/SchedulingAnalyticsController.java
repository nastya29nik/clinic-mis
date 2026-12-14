package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.PeakLoadResponse;
import com.clinic.mis.scheduling.dto.RoomUtilizationResponse;
import com.clinic.mis.scheduling.service.SchedulingAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/analytics/scheduling")
@PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
@Tag(name = "Аналитика расписания", description = "Отчёты по загрузке кабинетов и пиковым часам (ADMIN / CHIEF_DOCTOR)")
public class SchedulingAnalyticsController {

    private final SchedulingAnalyticsService analyticsService;

    public SchedulingAnalyticsController(SchedulingAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/room-utilization")
    @Operation(summary = "Загрузка кабинетов и доля отмен за период")
    public List<RoomUtilizationResponse> getRoomUtilization(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Schema(example = "2026-09-01")
            LocalDate dateFrom,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Schema(example = "2026-12-31")
            LocalDate dateTo,

            @RequestParam(defaultValue = "0") long minPlannedMinutes) {
        return analyticsService.getRoomUtilization(dateFrom, dateTo, minPlannedMinutes);
    }

    @GetMapping("/peak-hours")
    @Operation(summary = "Пиковые дни и часы приёма по специализациям")
    public List<PeakLoadResponse> getPeakHours(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Schema(example = "2026-09-01")
            LocalDate dateFrom,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Schema(example = "2026-12-31")
            LocalDate dateTo,

            @RequestParam(defaultValue = "1") long minVisits) {
        return analyticsService.getPeakHoursBySpecialization(dateFrom, dateTo, minVisits);
    }
}
