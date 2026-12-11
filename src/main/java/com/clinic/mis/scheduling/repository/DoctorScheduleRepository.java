package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.DoctorSchedule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long> {
    @EntityGraph(attributePaths = {"employee", "room"})
    List<DoctorSchedule> findByEmployeeIdOrderByDayOfWeekAscStartTimeAsc(Long employeeId);
}