package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.Specialization;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpecializationRepository extends JpaRepository<Specialization, Long> {
}
