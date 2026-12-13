package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.AppointmentBookRequest;
import com.clinic.mis.scheduling.dto.AppointmentResponse;
import com.clinic.mis.scheduling.entity.AppointmentStatus;
import com.clinic.mis.scheduling.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Записи на приём", description = "Просмотр и транзакционное бронирование визитов")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @GetMapping
    @Operation(summary = "Список записей на приём с фильтрацией и пагинацией")
    public Page<AppointmentResponse> getAll(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) OffsetDateTime from,
            @RequestParam(required = false) OffsetDateTime to,
            @ParameterObject @PageableDefault(size = 20, sort = {"startAt", "id"}) Pageable pageable) {
        return appointmentService.findAll(employeeId, patientId, status, from, to, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить запись на приём по ID")
    public AppointmentResponse getById(@PathVariable Long id) {
        return appointmentService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Забронировать слот к врачу")
    public ResponseEntity<AppointmentResponse> book(@Valid @RequestBody AppointmentBookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.book(request));
    }
}
