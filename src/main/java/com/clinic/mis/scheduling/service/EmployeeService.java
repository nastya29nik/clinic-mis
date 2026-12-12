package com.clinic.mis.scheduling.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.dto.EmployeeCreateRequest;
import com.clinic.mis.scheduling.dto.EmployeeResponse;
import com.clinic.mis.scheduling.dto.EmployeeUpdateRequest;
import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.EmployeeRole;
import com.clinic.mis.scheduling.entity.Specialization;
import com.clinic.mis.scheduling.repository.EmployeeRepository;
import com.clinic.mis.scheduling.repository.SpecializationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final SpecializationRepository specializationRepository;
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(EmployeeRepository employeeRepository,
                           SpecializationRepository specializationRepository,
                           PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.specializationRepository = specializationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<EmployeeResponse> findAll(EmployeeRole role, Long specializationId, Boolean active, Pageable pageable) {
        Specification<Employee> spec = (root, query, cb) -> cb.conjunction();
        if (role != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("role"), role));
        }
        if (specializationId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("specialization").get("id"), specializationId));
        }
        if (active != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("isActive"), active));
        }
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return employeeRepository.findAll(spec, stable).map(EmployeeResponse::from);
    }

    @Transactional(readOnly = true)
    public EmployeeResponse findById(Long id) {
        Employee employee = employeeRepository.findWithSpecializationById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Сотрудник с id=" + id + " не найден"));
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse create(EmployeeCreateRequest request) {
        Employee employee = new Employee();
        employee.setSpecialization(resolveSpecialization(request.specializationId()));
        employee.setFullName(request.fullName().trim());
        employee.setLogin(request.login().trim());
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employee.setPhone(request.phone().trim());
        employee.setRole(request.role());
        employee.setIsActive(true);

        Employee saved = employeeRepository.saveAndFlush(employee);
        return EmployeeResponse.from(saved);
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeUpdateRequest request) {
        Employee employee = employeeRepository.findWithSpecializationById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Сотрудник с id=" + id + " не найден"));
        employee.setSpecialization(resolveSpecialization(request.specializationId()));
        employee.setFullName(request.fullName().trim());
        employee.setPhone(request.phone().trim());
        employee.setRole(request.role());

        Employee saved = employeeRepository.saveAndFlush(employee);
        return EmployeeResponse.from(saved);
    }

    @Transactional
    public void archive(Long id) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Сотрудник с id=" + id + " не найден"));
        employee.setIsActive(false);
        employeeRepository.save(employee);
    }

    private Specialization resolveSpecialization(Long specializationId) {
        if (specializationId == null) {
            return null;
        }
        return specializationRepository.findById(specializationId)
                .orElseThrow(() -> new ResourceNotFoundException("Специализация с id=" + specializationId + " не найдена"));
    }
}
