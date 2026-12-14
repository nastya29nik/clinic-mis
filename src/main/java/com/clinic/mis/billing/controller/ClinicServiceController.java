package com.clinic.mis.billing.controller;

import com.clinic.mis.billing.dto.ClinicServiceRequest;
import com.clinic.mis.billing.dto.ClinicServiceResponse;
import com.clinic.mis.billing.service.PriceListService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/services")
@Tag(name = "Услуги", description = "Прайс-лист услуг клиники")
public class ClinicServiceController {

    private final PriceListService priceListService;

    public ClinicServiceController(PriceListService priceListService) {
        this.priceListService = priceListService;
    }

    @GetMapping
    @Operation(summary = "Список услуг с фильтрацией по категории и активности")
    public Page<ClinicServiceResponse> getAll(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return priceListService.findAll(category, active, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить услугу по ID")
    public ClinicServiceResponse getById(@PathVariable Long id) {
        return priceListService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Добавить услугу (ADMIN / CHIEF_DOCTOR)")
    public ResponseEntity<ClinicServiceResponse> create(@Valid @RequestBody ClinicServiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(priceListService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Обновить услугу (ADMIN / CHIEF_DOCTOR)")
    public ClinicServiceResponse update(@PathVariable Long id, @Valid @RequestBody ClinicServiceRequest request) {
        return priceListService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Удалить услугу")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        priceListService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
