package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
}