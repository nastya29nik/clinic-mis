package com.clinic.mis.billing.controller;

import com.clinic.mis.billing.dto.CumulativeRevenueResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueRankResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueResponse;
import com.clinic.mis.billing.dto.SpecializationRevenueResponse;
import com.clinic.mis.billing.service.BillingReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('CHIEF_DOCTOR')")
@Tag(name = "Финансовые отчёты", description = "Выручка и средний чек клиники")
public class BillingReportController {

    private final BillingReportService billingReportService;

    public BillingReportController(BillingReportService billingReportService) {
        this.billingReportService = billingReportService;
    }

    @GetMapping("/monthly-revenue")
    @Operation(summary = "Прочитать отчёт по месячной выручке")
    public List<MonthlyRevenueResponse> getMonthlyRevenue() {
        return billingReportService.findMonthlyRevenue();
    }

    @GetMapping("/monthly-revenue/cumulative")
    @Operation(summary = "Накопительная выручка клиники по месяцам")
    public List<CumulativeRevenueResponse> getCumulativeMonthlyRevenue() {
        return billingReportService.findCumulativeMonthlyRevenue();
    }

    @GetMapping("/monthly-revenue/ranking")
    @Operation(summary = "Рейтинг месяцев по выручке")
    public List<MonthlyRevenueRankResponse> getMonthlyRevenueRanking() {
        return billingReportService.findMonthlyRevenueRanking();
    }

    @PostMapping("/monthly-revenue/refresh")
    @Operation(summary = "Обновить отчёт по месячной выручке")
    public ResponseEntity<Void> refreshMonthlyRevenue() {
        billingReportService.refreshMonthlyRevenue();
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/specialization-revenue")
    @Operation(summary = "Топ услуг по выручке и средний чек по специализациям")
    public List<SpecializationRevenueResponse> getSpecializationRevenue(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "5") int top) {
        return billingReportService.findSpecializationRevenue(dateFrom, dateTo, top);
    }
}
