package com.clinic.mis.scheduling.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.dto.AppointmentBookRequest;
import com.clinic.mis.scheduling.dto.AppointmentResponse;
import com.clinic.mis.scheduling.entity.Appointment;
import com.clinic.mis.scheduling.entity.AppointmentStatus;
import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.Room;
import com.clinic.mis.scheduling.repository.AppointmentRepository;
import com.clinic.mis.scheduling.repository.DoctorScheduleRepository;
import com.clinic.mis.scheduling.repository.EmployeeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AppointmentService {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Europe/Moscow");

    private final AppointmentRepository appointmentRepository;
    private final EmployeeRepository employeeRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final JdbcTemplate jdbcTemplate;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              EmployeeRepository employeeRepository,
                              DoctorScheduleRepository scheduleRepository,
                              JdbcTemplate jdbcTemplate) {
        this.appointmentRepository = appointmentRepository;
        this.employeeRepository = employeeRepository;
        this.scheduleRepository = scheduleRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> findAll(Long employeeId,
                                             Long patientId,
                                             AppointmentStatus status,
                                             OffsetDateTime from,
                                             OffsetDateTime to,
                                             Pageable pageable) {
        Specification<Appointment> spec = (root, query, cb) -> cb.conjunction();
        if (employeeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId));
        }
        if (patientId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("patientId"), patientId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("startAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("endAt"), to));
        }
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return appointmentRepository.findAll(spec, stable).map(AppointmentResponse::from);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse findById(Long id) {
        Appointment appointment = appointmentRepository.findWithEmployeeById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Запись на приём с id=" + id + " не найдена"));
        return AppointmentResponse.from(appointment);
    }

    @Transactional
    public AppointmentResponse book(AppointmentBookRequest request) {
        if (!request.endAt().isAfter(request.startAt())) {
            throw new IllegalArgumentException("Время окончания приёма должно быть позже времени начала");
        }
        if (!request.startAt().isAfter(OffsetDateTime.now())) {
            throw new IllegalArgumentException("Нельзя записаться на приём в прошлом");
        }

        Boolean patientExists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM patients WHERE id = ?)",
                Boolean.class,
                request.patientId()
        );
        if (!Boolean.TRUE.equals(patientExists)) {
            throw new ResourceNotFoundException("Пациент с id=" + request.patientId() + " не найден");
        }

        Employee doctor = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Врач с id=" + request.employeeId() + " не найден"));
        if (!Boolean.TRUE.equals(doctor.getIsActive())) {
            throw new IllegalStateException("Врач находится в архиве и не ведёт приём");
        }

        var localStart = request.startAt().atZoneSameInstant(CLINIC_ZONE);
        var localEnd = request.endAt().atZoneSameInstant(CLINIC_ZONE);
        if (!localStart.toLocalDate().equals(localEnd.toLocalDate())) {
            throw new IllegalArgumentException("Визит должен начинаться и заканчиваться в один календарный день");
        }

        int dayOfWeek = localStart.getDayOfWeek().getValue();
        var shifts = scheduleRepository.findByEmployeeIdAndDayOfWeekForUpdate(doctor.getId(), dayOfWeek);

        var matchedShift = shifts.stream()
                .filter(s -> !localStart.toLocalTime().isBefore(s.getStartTime())
                        && !localEnd.toLocalTime().isAfter(s.getEndTime()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Время приёма не попадает в график смен врача id=" + doctor.getId()));

        Room room = matchedShift.getRoom();
        if (!Boolean.TRUE.equals(room.getIsActive())) {
            throw new IllegalStateException("Кабинет находится в архиве");
        }

        Appointment appointment = new Appointment();
        appointment.setPatientId(request.patientId());
        appointment.setEmployee(doctor);
        appointment.setRoom(room);
        appointment.setStartAt(request.startAt());
        appointment.setEndAt(request.endAt());
        appointment.setStatus(AppointmentStatus.SCHEDULED);

        Appointment saved = appointmentRepository.saveAndFlush(appointment);
        return AppointmentResponse.from(saved);
    }
}
