package com.clinic.mis.scheduling.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.dto.AvailableSlotResponse;
import com.clinic.mis.scheduling.dto.DoctorScheduleRequest;
import com.clinic.mis.scheduling.dto.DoctorScheduleResponse;
import com.clinic.mis.scheduling.entity.DoctorSchedule;
import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.EmployeeRole;
import com.clinic.mis.scheduling.entity.Room;
import com.clinic.mis.scheduling.repository.DoctorScheduleRepository;
import com.clinic.mis.scheduling.repository.EmployeeRepository;
import com.clinic.mis.scheduling.repository.RoomRepository;
import com.clinic.mis.scheduling.repository.SlotSearchRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class DoctorScheduleService {

    private final DoctorScheduleRepository scheduleRepository;
    private final EmployeeRepository employeeRepository;
    private final RoomRepository roomRepository;
    private final SlotSearchRepository slotSearchRepository;

    public DoctorScheduleService(DoctorScheduleRepository scheduleRepository,
                                 EmployeeRepository employeeRepository,
                                 RoomRepository roomRepository,
                                 SlotSearchRepository slotSearchRepository) {
        this.scheduleRepository = scheduleRepository;
        this.employeeRepository = employeeRepository;
        this.roomRepository = roomRepository;
        this.slotSearchRepository = slotSearchRepository;
    }

    @Transactional(readOnly = true)
    public Page<DoctorScheduleResponse> findAll(Long employeeId, Long roomId, Integer dayOfWeek, Pageable pageable) {
        Specification<DoctorSchedule> spec = (root, query, cb) -> cb.conjunction();
        if (employeeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId));
        }
        if (roomId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("room").get("id"), roomId));
        }
        if (dayOfWeek != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("dayOfWeek"), dayOfWeek));
        }
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return scheduleRepository.findAll(spec, stable).map(DoctorScheduleResponse::from);
    }

    @Transactional(readOnly = true)
    public DoctorScheduleResponse findById(Long id) {
        DoctorSchedule schedule = scheduleRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Смена с id=" + id + " не найдена"));
        return DoctorScheduleResponse.from(schedule);
    }

    @Transactional
    public DoctorScheduleResponse create(DoctorScheduleRequest request) {
        Employee employee = resolveDoctor(request.employeeId());
        Room room = resolveActiveRoom(request.roomId());

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setEmployee(employee);
        schedule.setRoom(room);
        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());

        DoctorSchedule saved = scheduleRepository.saveAndFlush(schedule);
        return DoctorScheduleResponse.from(saved);
    }

    @Transactional
    public DoctorScheduleResponse update(Long id, DoctorScheduleRequest request) {
        DoctorSchedule schedule = scheduleRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Смена с id=" + id + " не найдена"));
        schedule.setEmployee(resolveDoctor(request.employeeId()));
        schedule.setRoom(resolveActiveRoom(request.roomId()));
        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());

        DoctorSchedule saved = scheduleRepository.saveAndFlush(schedule);
        return DoctorScheduleResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        if (!scheduleRepository.existsById(id)) {
            throw new ResourceNotFoundException("Смена с id=" + id + " не найдена");
        }
        scheduleRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<AvailableSlotResponse> findAvailableSlots(LocalDate dateFrom,
                                                          LocalDate dateTo,
                                                          Long employeeId,
                                                          Long specializationId,
                                                          int slotMinutes) {
        if (dateTo.isBefore(dateFrom)) {
            throw new IllegalArgumentException("Дата окончания не может быть раньше даты начала");
        }
        if (ChronoUnit.DAYS.between(dateFrom, dateTo) > 31) {
            throw new IllegalArgumentException("Период поиска слотов не может превышать 31 день");
        }
        if (slotMinutes < 15 || slotMinutes > 120) {
            throw new IllegalArgumentException("Длительность слота должна быть от 15 до 120 минут");
        }
        return slotSearchRepository.findAvailableSlots(dateFrom, dateTo, employeeId, specializationId, slotMinutes);
    }

    private Employee resolveDoctor(Long employeeId) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Сотрудник с id=" + employeeId + " не найден"));
        if (!Boolean.TRUE.equals(employee.getIsActive())) {
            throw new IllegalStateException("Нельзя назначить смену архивному сотруднику");
        }
        if (employee.getRole() == EmployeeRole.ADMIN) {
            throw new IllegalArgumentException("Администратору нельзя назначать врачебную смену");
        }
        return employee;
    }

    private Room resolveActiveRoom(Long roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Кабинет с id=" + roomId + " не найден"));
        if (!Boolean.TRUE.equals(room.getIsActive())) {
            throw new IllegalStateException("Нельзя назначить смену в архивный кабинет");
        }
        return room;
    }
}
