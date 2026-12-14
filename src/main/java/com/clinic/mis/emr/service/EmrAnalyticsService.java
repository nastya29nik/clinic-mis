package com.clinic.mis.emr.service;

import com.clinic.mis.emr.dto.DoctorDiagnosisStatsDto;
import com.clinic.mis.emr.dto.LostRevenueAppointmentDto;
import com.clinic.mis.emr.dto.PatientVisitHistoryDto;
import com.clinic.mis.emr.repository.PatientRepository;
import com.clinic.mis.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class EmrAnalyticsService {

    private final JdbcTemplate jdbcTemplate;
    private final PatientRepository patientRepository;

    public EmrAnalyticsService(JdbcTemplate jdbcTemplate, PatientRepository patientRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.patientRepository = patientRepository;
    }

    public List<PatientVisitHistoryDto> getPatientVisitHistory(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Пациент с id=" + patientId + " не найден");
        }

        String sql = """
                SELECT
                    ROW_NUMBER() OVER (PARTITION BY a.patient_id ORDER BY a.start_at) AS visit_number,
                    a.id                                                               AS appointment_id,
                    a.start_at,
                    a.end_at,
                    a.status,
                    e.full_name                                                        AS doctor_name,
                    s.name                                                             AS specialization_name,
                    mr.diagnosis_text,
                    LAG(a.start_at) OVER (PARTITION BY a.patient_id ORDER BY a.start_at) AS previous_visit_at,
                    (
                        (a.start_at AT TIME ZONE 'Europe/Moscow')::date
                        - LAG((a.start_at AT TIME ZONE 'Europe/Moscow')::date)
                              OVER (PARTITION BY a.patient_id ORDER BY a.start_at)
                    ) AS days_since_previous_visit
                FROM appointments a
                JOIN employees e ON e.id = a.employee_id
                LEFT JOIN specializations s ON s.id = e.specialization_id
                LEFT JOIN medical_records mr ON mr.appointment_id = a.id
                WHERE a.patient_id = ?
                  AND a.status <> 'CANCELLED'
                ORDER BY a.start_at ASC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> new PatientVisitHistoryDto(
                rs.getLong("visit_number"),
                rs.getLong("appointment_id"),
                rs.getObject("start_at", OffsetDateTime.class),
                rs.getObject("end_at", OffsetDateTime.class),
                rs.getString("status"),
                rs.getString("doctor_name"),
                rs.getString("specialization_name"),
                rs.getString("diagnosis_text"),
                rs.getObject("previous_visit_at", OffsetDateTime.class),
                rs.getObject("days_since_previous_visit", Integer.class)
        ), patientId);
    }

    public List<LostRevenueAppointmentDto> getLostRevenueAppointments() {
        String sql = """
                SELECT
                    a.id          AS appointment_id,
                    a.start_at,
                    a.end_at,
                    p.id          AS patient_id,
                    p.full_name   AS patient_name,
                    p.phone       AS patient_phone,
                    e.full_name   AS doctor_name,
                    s.name        AS specialization_name,
                    EXISTS (
                        SELECT 1
                        FROM medical_records mr
                        WHERE mr.appointment_id = a.id
                    ) AS has_medical_record
                FROM appointments a
                JOIN patients p ON p.id = a.patient_id
                JOIN employees e ON e.id = a.employee_id
                LEFT JOIN specializations s ON s.id = e.specialization_id
                WHERE a.status = 'COMPLETED'
                  AND NOT EXISTS (
                      SELECT 1
                      FROM invoices inv
                      WHERE inv.appointment_id = a.id
                  )
                ORDER BY a.start_at DESC, a.id DESC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> new LostRevenueAppointmentDto(
                rs.getLong("appointment_id"),
                rs.getObject("start_at", OffsetDateTime.class),
                rs.getObject("end_at", OffsetDateTime.class),
                rs.getLong("patient_id"),
                rs.getString("patient_name"),
                rs.getString("patient_phone"),
                rs.getString("doctor_name"),
                rs.getString("specialization_name"),
                rs.getBoolean("has_medical_record")
        ));
    }

    public List<DoctorDiagnosisStatsDto> getDoctorDiagnosisStats(int minCases) {
        if (minCases < 1) {
            throw new IllegalArgumentException("Минимальное количество случаев должно быть >= 1");
        }

        String sql = """
                WITH doctor_records AS (
                    SELECT
                        e.id        AS employee_id,
                        e.full_name AS doctor_name,
                        s.name      AS specialization_name,
                        a.patient_id,
                        mr.diagnosis_text,
                        COUNT(*) OVER (PARTITION BY e.id, a.patient_id) AS visits_by_patient_to_doctor
                    FROM medical_records mr
                    JOIN appointments a ON a.id = mr.appointment_id
                    JOIN employees e ON e.id = a.employee_id
                    LEFT JOIN specializations s ON s.id = e.specialization_id
                    WHERE a.status = 'COMPLETED'
                )
                SELECT
                    employee_id,
                    doctor_name,
                    specialization_name,
                    diagnosis_text,
                    COUNT(*)                                                AS total_cases,
                    COUNT(DISTINCT patient_id)                              AS unique_patients,
                    COUNT(*) FILTER (WHERE visits_by_patient_to_doctor > 1) AS repeat_visit_cases
                FROM doctor_records
                GROUP BY employee_id, doctor_name, specialization_name, diagnosis_text
                HAVING COUNT(*) >= ?
                ORDER BY total_cases DESC, doctor_name ASC, diagnosis_text ASC
                """;

        return jdbcTemplate.query(sql, (rs, rowNum) -> new DoctorDiagnosisStatsDto(
                rs.getLong("employee_id"),
                rs.getString("doctor_name"),
                rs.getString("specialization_name"),
                rs.getString("diagnosis_text"),
                rs.getLong("total_cases"),
                rs.getLong("unique_patients"),
                rs.getLong("repeat_visit_cases")
        ), minCases);
    }
}