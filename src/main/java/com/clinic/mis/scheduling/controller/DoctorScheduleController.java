package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.DoctorScheduleRequest;
import com.clinic.mis.scheduling.dto.DoctorScheduleResponse;
import com.clinic.mis.scheduling.service.DoctorScheduleService;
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
@RequestMapping("/api/schedules")
@Tag(name = "График смен", description = "Расписание работы врачей по кабинетам")
public class DoctorScheduleController {

    private final DoctorScheduleService scheduleService;

    public DoctorScheduleController(DoctorScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping
    @Operation(summary = "Получить расписание смен с фильтрацией")
    public Page<DoctorScheduleResponse> getAll(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Integer dayOfWeek,
            @ParameterObject @PageableDefault(size = 20, sort = {"dayOfWeek", "startTime", "id"}) Pageable pageable) {
        return scheduleService.findAll(employeeId, roomId, dayOfWeek, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить смену по ID")
    public DoctorScheduleResponse getById(@PathVariable Long id) {
        return scheduleService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Добавить смену врача (защита EXCLUDE от наложений)")
    public ResponseEntity<DoctorScheduleResponse> create(@Valid @RequestBody DoctorScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Изменить смену врача")
    public DoctorScheduleResponse update(@PathVariable Long id, @Valid @RequestBody DoctorScheduleRequest request) {
        return scheduleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Удалить смену врача")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        scheduleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
