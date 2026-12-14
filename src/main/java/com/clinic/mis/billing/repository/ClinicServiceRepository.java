package com.clinic.mis.billing.repository;

import com.clinic.mis.billing.entity.ClinicService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ClinicServiceRepository extends JpaRepository<ClinicService, Long>, JpaSpecificationExecutor<ClinicService> {
}
