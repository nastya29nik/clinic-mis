package com.clinic.mis.emr.repository;

import com.clinic.mis.emr.model.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PatientRepository extends JpaRepository<Patient, Long> {

    boolean existsByPhone(String phone);

    boolean existsBySnils(String snils);

    Optional<Patient> findByPhone(String phone);
}