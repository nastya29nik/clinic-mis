package com.clinic.mis.scheduling.controller;

import com.clinic.mis.scheduling.dto.RoomRequest;
import com.clinic.mis.scheduling.dto.RoomResponse;
import com.clinic.mis.scheduling.service.RoomService;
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
@RequestMapping("/api/rooms")
@Tag(name = "Кабинеты", description = "Управление кабинетами клиники")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping
    @Operation(summary = "Список кабинетов с фильтрацией по этажу и активности")
    public Page<RoomResponse> getAll(
            @RequestParam(required = false) Integer floor,
            @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return roomService.findAll(floor, active, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить кабинет по ID")
    public RoomResponse getById(@PathVariable Long id) {
        return roomService.findById(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Добавить кабинет (ADMIN / CHIEF_DOCTOR)")
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody RoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Обновить кабинет (ADMIN / CHIEF_DOCTOR)")
    public RoomResponse update(@PathVariable Long id, @Valid @RequestBody RoomRequest request) {
        return roomService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'CHIEF_DOCTOR')")
    @Operation(summary = "Архивировать кабинет")
    public ResponseEntity<Void> archive(@PathVariable Long id) {
        roomService.archive(id);
        return ResponseEntity.noContent().build();
    }
}
