package com.clinic.mis.billing.controller;

import com.clinic.mis.billing.dto.MonthlyRevenueResponse;
import com.clinic.mis.billing.service.BillingReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reports/monthly-revenue")
@PreAuthorize("hasRole('CHIEF_DOCTOR')")
@Tag(name = "Финансовые отчёты", description = "Месячная выручка клиники")
public class BillingReportController {

    private final BillingReportService billingReportService;

    public BillingReportController(BillingReportService billingReportService) {
        this.billingReportService = billingReportService;
    }

    @GetMapping
    @Operation(summary = "Прочитать отчёт по месячной выручке")
    public List<MonthlyRevenueResponse> getMonthlyRevenue() {
        return billingReportService.findMonthlyRevenue();
    }

    @PostMapping("/refresh")
    @Operation(summary = "Обновить отчёт по месячной выручке")
    public ResponseEntity<Void> refreshMonthlyRevenue() {
        billingReportService.refreshMonthlyRevenue();
        return ResponseEntity.noContent().build();
    }
}
