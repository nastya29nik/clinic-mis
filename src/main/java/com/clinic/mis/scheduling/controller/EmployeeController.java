package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.EmployeeCreateRequest;
import com.clinic.mis.scheduling.dto.EmployeeResponse;
import com.clinic.mis.scheduling.dto.EmployeeUpdateRequest;
import com.clinic.mis.scheduling.entity.EmployeeRole;
import com.clinic.mis.scheduling.service.EmployeeService;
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
@RequestMapping("/api/employees")
@Tag(name = "Сотрудники", description = "Управление врачами и персоналом клиники")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    @Operation(summary = "Список сотрудников с фильтрацией и пагинацией")
    public Page<EmployeeResponse> getAll(
            @RequestParam(required = false) EmployeeRole role,
            @RequestParam(required = false) Long specializationId,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return employeeService.findAll(role, specializationId, active, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить сотрудника по ID")
    public EmployeeResponse getById(@PathVariable Long id) {
        return employeeService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Создать сотрудника (ADMIN / CHIEF_DOCTOR)")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Обновить данные сотрудника (ADMIN / CHIEF_DOCTOR)")
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeUpdateRequest request) {
        return employeeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Архивировать сотрудника (мягкое удаление)")
    public ResponseEntity<Void> archive(@PathVariable Long id) {
        employeeService.archive(id);
        return ResponseEntity.noContent().build();
    }
}
