package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.DoctorSchedule;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Long>, JpaSpecificationExecutor<DoctorSchedule> {

    @Override
    @EntityGraph(attributePaths = {"employee", "room"})
    Page<DoctorSchedule> findAll(Specification<DoctorSchedule> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "room"})
    Optional<DoctorSchedule> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"employee", "room"})
    List<DoctorSchedule> findByEmployeeIdOrderByDayOfWeekAscStartTimeAscIdAsc(Long employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT ds FROM DoctorSchedule ds
            WHERE ds.employee.id = :employeeId
              AND ds.dayOfWeek = :dayOfWeek
            ORDER BY ds.id ASC
            """)
    List<DoctorSchedule> findByEmployeeIdAndDayOfWeekForUpdate(
            @Param("employeeId") Long employeeId,
            @Param("dayOfWeek") Integer dayOfWeek);
}