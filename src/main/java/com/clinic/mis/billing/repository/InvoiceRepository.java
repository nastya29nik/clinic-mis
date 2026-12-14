package com.clinic.mis.billing.repository;

import com.clinic.mis.billing.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByAppointmentId(Long appointmentId);
}
