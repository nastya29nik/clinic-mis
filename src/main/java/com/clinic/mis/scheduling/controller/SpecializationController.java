package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.SpecializationRequest;
import com.clinic.mis.scheduling.dto.SpecializationResponse;
import com.clinic.mis.scheduling.service.SpecializationService;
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
@RequestMapping("/api/specializations")
@Tag(name = "Специализации", description = "Справочник врачебных специализаций")
public class SpecializationController {

    private final SpecializationService specializationService;

    public SpecializationController(SpecializationService specializationService) {
        this.specializationService = specializationService;
    }

    @GetMapping
    @Operation(summary = "Список специализаций с пагинацией")
    public Page<SpecializationResponse> getAll(
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return specializationService.findAll(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить специализацию по ID")
    public SpecializationResponse getById(@PathVariable Long id) {
        return specializationService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Создать специализацию (ADMIN / CHIEF_DOCTOR)")
    public ResponseEntity<SpecializationResponse> create(@Valid @RequestBody SpecializationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(specializationService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Обновить специализацию (ADMIN / CHIEF_DOCTOR)")
    public SpecializationResponse update(@PathVariable Long id, @Valid @RequestBody SpecializationRequest request) {
        return specializationService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Удалить специализацию")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        specializationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
