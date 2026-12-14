package com.clinic.mis.billing.controller;

import com.clinic.mis.billing.dto.InvoiceDetailsResponse;
import com.clinic.mis.billing.dto.PayInvoiceRequest;
import com.clinic.mis.billing.dto.UnpaidInvoiceResponse;
import com.clinic.mis.billing.service.BillingReportService;
import com.clinic.mis.billing.service.BillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/invoices")
@PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
@Tag(name = "Счета", description = "Просмотр и оплата счетов")
public class InvoiceController {

    private final BillingService billingService;
    private final BillingReportService billingReportService;

    public InvoiceController(BillingService billingService, BillingReportService billingReportService) {
        this.billingService = billingService;
        this.billingReportService = billingReportService;
    }

    @GetMapping("/unpaid")
    @Operation(summary = "Список неоплаченных счетов")
    public List<UnpaidInvoiceResponse> getUnpaidInvoices() {
        return billingReportService.findUnpaidInvoices();
    }

    @GetMapping("/{id}/details")
    @Operation(summary = "Детализация счёта")
    public InvoiceDetailsResponse getInvoiceDetails(@PathVariable Long id) {
        return billingReportService.findInvoiceDetails(id);
    }

    @PostMapping("/{id}/pay")
    @Operation(summary = "Зафиксировать оплату счёта")
    public ResponseEntity<Void> pay(@PathVariable Long id, @Valid @RequestBody PayInvoiceRequest request) {
        billingService.payInvoice(id, request.paymentMethod());
        return ResponseEntity.noContent().build();
    }
}
