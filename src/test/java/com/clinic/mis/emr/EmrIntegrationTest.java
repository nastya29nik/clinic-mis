package com.clinic.mis.emr;

import com.clinic.mis.TestcontainersConfiguration;
import com.clinic.mis.billing.dto.InvoiceItemRequest;
import com.clinic.mis.billing.entity.PaymentMethod;
import com.clinic.mis.billing.repository.InvoiceRepository;
import com.clinic.mis.billing.service.BillingService;
import com.clinic.mis.emr.dto.*;
import com.clinic.mis.emr.repository.MedicalRecordRepository;
import com.clinic.mis.emr.service.EmrAnalyticsService;
import com.clinic.mis.emr.service.MedicalRecordService;
import com.clinic.mis.emr.service.PatientService;
import com.clinic.mis.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class EmrIntegrationTest {

    private static final AtomicInteger SLOT_SEQ = new AtomicInteger(0);
    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");

    @Autowired
    private PatientService patientService;

    @Autowired
    private MedicalRecordService medicalRecordService;

    @Autowired
    private EmrAnalyticsService emrAnalyticsService;

    @Autowired
    private BillingService billingService;

    @Autowired
    private MedicalRecordRepository medicalRecordRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private PatientResponseDto createTestPatient(String suffix) {
        return patientService.createPatient(new PatientRequestDto(
                "Тестовый Пациент " + suffix,
                LocalDate.of(1995, 5, 20),
                "+7999" + String.format("%07d", Math.abs(suffix.hashCode()) % 10_000_000),
                "POL-" + suffix,
                null
        ));
    }

    private Long createAppointmentInDoctorIvanovShift(Long patientId, int weeksAhead, DayOfWeek dayOfWeek) {
        Long doctorId = jdbcTemplate.queryForObject(
                "SELECT id FROM employees WHERE login = 'doctor_ivanov'", Long.class);

        LocalDate date = LocalDate.now(MOSCOW)
                .plusWeeks(weeksAhead)
                .with(TemporalAdjusters.nextOrSame(dayOfWeek));

        int slotIdx = SLOT_SEQ.getAndIncrement() % 10;
        LocalTime startTime = LocalTime.of(9, 0).plusMinutes(slotIdx * 30L);
        OffsetDateTime startAt = date.atTime(startTime).atZone(MOSCOW).toOffsetDateTime();
        OffsetDateTime endAt = startAt.plusMinutes(30);

        return jdbcTemplate.queryForObject(
                "INSERT INTO appointments (patient_id, employee_id, start_at, end_at) VALUES (?, ?, ?, ?) RETURNING id",
                Long.class,
                patientId, doctorId, startAt, endAt
        );
    }

    @Test
    void shouldCompleteAppointmentOnMedicalRecordInsert_andEnforceOneToOne() {
        PatientResponseDto patient = createTestPatient("one-to-one");
        Long appointmentId = createAppointmentInDoctorIvanovShift(patient.id(), 4, DayOfWeek.MONDAY);

        MedicalRecordResponseDto created = medicalRecordService.createMedicalRecord(new MedicalRecordRequestDto(
                appointmentId,
                "Боль в горле",
                "Болеет 2 дня",
                "Состояние удовлетворительное",
                "J06.9 ОРВИ",
                "Покой",
                List.of(new InvoiceItemRequest(1L, 1))
        ));

        assertThat(created.id()).isNotNull();
        assertThat(created.invoiceId()).isNotNull();

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM appointments WHERE id = ?", String.class, appointmentId);
        assertThat(status).isEqualTo("COMPLETED");

        assertThatThrownBy(() -> medicalRecordService.createMedicalRecord(new MedicalRecordRequestDto(
                appointmentId, "Повтор", null, "Норма", "J06.9", null, null)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldForbidMedicalRecordForCancelledAppointment() {
        PatientResponseDto patient = createTestPatient("cancelled");
        Long appointmentId = createAppointmentInDoctorIvanovShift(patient.id(), 5, DayOfWeek.TUESDAY);

        medicalRecordService.cancelAppointment(appointmentId, "Пациент не пришёл");

        assertThatThrownBy(() -> medicalRecordService.createMedicalRecord(new MedicalRecordRequestDto(
                appointmentId, "Жалобы", null, "Норма", "Z00.0", null, null)))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("отменённого визита");
    }

    @Test
    void shouldWriteAuditLog_ignoreEmptyUpdate_andForbidDeleteForAppUser() {
        PatientResponseDto patient = createTestPatient("audit");
        Long appointmentId = createAppointmentInDoctorIvanovShift(patient.id(), 6, DayOfWeek.WEDNESDAY);

        Integer insertLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE table_name = 'appointments' AND record_id = ? AND operation = 'INSERT'",
                Integer.class, appointmentId);
        assertThat(insertLogs).isEqualTo(1);

        jdbcTemplate.update("UPDATE appointments SET status = status WHERE id = ?", appointmentId);
        Integer updateLogsAfterEmpty = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE table_name = 'appointments' AND record_id = ? AND operation = 'UPDATE'",
                Integer.class, appointmentId);
        assertThat(updateLogsAfterEmpty).isZero();

        jdbcTemplate.update("UPDATE appointments SET status = 'IN_PROGRESS' WHERE id = ?", appointmentId);
        Integer updateLogsAfterReal = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log WHERE table_name = 'appointments' AND record_id = ? AND operation = 'UPDATE'",
                Integer.class, appointmentId);
        assertThat(updateLogsAfterReal).isEqualTo(1);

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(tx -> {
            jdbcTemplate.execute("SET LOCAL ROLE clinic_app_user");
            jdbcTemplate.update("DELETE FROM audit_log WHERE record_id = ?", appointmentId);
        })).isInstanceOf(DataAccessException.class);
    }

    @Test
    void shouldRollbackWholeTransactionWhenBillingFails() {
        PatientResponseDto patient = createTestPatient("rollback");
        Long appointmentId = createAppointmentInDoctorIvanovShift(patient.id(), 7, DayOfWeek.THURSDAY);

        assertThatThrownBy(() -> medicalRecordService.createMedicalRecord(new MedicalRecordRequestDto(
                appointmentId,
                "Головная боль",
                null,
                "АД 120/80",
                "R51 Головная боль",
                null,
                List.of(new InvoiceItemRequest(999999L, 1))
        ))).isInstanceOf(ResourceNotFoundException.class);

        assertThat(medicalRecordRepository.existsByAppointmentId(appointmentId)).isFalse();
        assertThat(invoiceRepository.existsByAppointmentId(appointmentId)).isFalse();

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM appointments WHERE id = ?", String.class, appointmentId);
        assertThat(status).isEqualTo("SCHEDULED");
    }

    @Test
    void shouldCancelUnpaidInvoiceAtomically_andRejectPaidOrCompleted() {
        PatientResponseDto patient = createTestPatient("cancel-proc");
        Long unpaidApptId = createAppointmentInDoctorIvanovShift(patient.id(), 8, DayOfWeek.MONDAY);
        Long unpaidInvoiceId = billingService.createInvoiceForAppointment(
                unpaidApptId, List.of(new InvoiceItemRequest(1L, 1)));

        medicalRecordService.cancelAppointment(unpaidApptId, "Отмена по звонку");

        String apptStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM appointments WHERE id = ?", String.class, unpaidApptId);
        String invStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM invoices WHERE id = ?", String.class, unpaidInvoiceId);
        assertThat(apptStatus).isEqualTo("CANCELLED");
        assertThat(invStatus).isEqualTo("CANCELLED");

        Long paidApptId = createAppointmentInDoctorIvanovShift(patient.id(), 9, DayOfWeek.TUESDAY);
        Long paidInvoiceId = billingService.createInvoiceForAppointment(
                paidApptId, List.of(new InvoiceItemRequest(1L, 1)));
        billingService.payInvoice(paidInvoiceId, PaymentMethod.CARD);

        assertThatThrownBy(() -> medicalRecordService.cancelAppointment(paidApptId, "Попытка отмены"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("уже оплачен");
    }

    @Test
    void shouldCalculateVisitHistoryAndLostRevenueCorrectly() {
        PatientResponseDto patient = createTestPatient("analytics");
        Long firstApptId = createAppointmentInDoctorIvanovShift(patient.id(), 10, DayOfWeek.MONDAY);
        Long secondApptId = createAppointmentInDoctorIvanovShift(patient.id(), 10, DayOfWeek.FRIDAY);

        medicalRecordService.createMedicalRecord(new MedicalRecordRequestDto(
                firstApptId, "Жалоба", null, "Норма", "Z00.0", null, null));

        assertThat(emrAnalyticsService.getLostRevenueAppointments())
                .anyMatch(item -> item.appointmentId().equals(firstApptId) && item.hasMedicalRecord());

        List<PatientVisitHistoryDto> history = emrAnalyticsService.getPatientVisitHistory(patient.id());
        assertThat(history).hasSize(2);
        assertThat(history.get(0).visitNumber()).isEqualTo(1L);
        assertThat(history.get(0).daysSincePreviousVisit()).isNull();
        assertThat(history.get(1).visitNumber()).isEqualTo(2L);
        assertThat(history.get(1).appointmentId()).isEqualTo(secondApptId);
        assertThat(history.get(1).daysSincePreviousVisit()).isEqualTo(4);
    }
}