package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.EmployeeRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    @EntityGraph(attributePaths = "specialization")
    Page<Employee> findByIsActive(Boolean isActive, Pageable pageable);

    @EntityGraph(attributePaths = "specialization")
    Page<Employee> findByRoleAndIsActive(EmployeeRole role, Boolean isActive, Pageable pageable);
}
