package com.clinic.mis.scheduling;

import com.clinic.mis.TestcontainersConfiguration;
import com.clinic.mis.scheduling.dto.AppointmentBookRequest;
import com.clinic.mis.scheduling.dto.PeakLoadResponse;
import com.clinic.mis.scheduling.dto.RoomUtilizationResponse;
import com.clinic.mis.scheduling.dto.ScheduleBatchImportResponse;
import com.clinic.mis.scheduling.service.AppointmentService;
import com.clinic.mis.scheduling.service.ScheduleImportService;
import com.clinic.mis.scheduling.service.SchedulingAnalyticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchedulingIntegrationTest {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Europe/Moscow");

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private ScheduleImportService scheduleImportService;

    @Autowired
    private SchedulingAnalyticsService analyticsService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Гонка потоков: 10 параллельных запросов в один слот -> 1 успех, 9 отказов")
    void testConcurrentBookingRaceCondition() throws InterruptedException {
        LocalDate futureMonday = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .plusWeeks(15);
        OffsetDateTime startAt = futureMonday.atTime(LocalTime.of(14, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime endAt = futureMonday.atTime(LocalTime.of(14, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();
        Long doctorId = 3L;

        int threadsCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadsCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadsCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Throwable> unexpectedErrors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 1; i <= threadsCount; i++) {
            final long patientId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    appointmentService.book(new AppointmentBookRequest(patientId, doctorId, startAt, endAt));
                    successCount.incrementAndGet();
                } catch (DataAccessException | IllegalStateException ex) {
                    conflictCount.incrementAndGet();
                } catch (Throwable ex) {
                    unexpectedErrors.add(ex);
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        endLatch.await();
        executor.shutdown();

        assertThat(unexpectedErrors).isEmpty();
        assertThat(successCount.get())
                .as("Ровно одна транзакция должна успешно занять слот")
                .isEqualTo(1);
        assertThat(conflictCount.get())
                .as("Остальные 9 потоков должны получить отказ из-за блокировки/EXCLUDE")
                .isEqualTo(9);

        Integer countInDb = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM appointments WHERE employee_id = ? AND start_at = ?",
                Integer.class,
                doctorId, startAt
        );
        assertThat(countInDb).isEqualTo(1);
    }

    @Test
    @DisplayName("Атомарность и откат транзакции: при конфликте не создаётся ни запись, ни аудит")
    void testBookingRollbackOnConflict() {
        LocalDate futureTuesday = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.TUESDAY))
                .plusWeeks(15);
        OffsetDateTime startAt = futureTuesday.atTime(LocalTime.of(9, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime endAt = futureTuesday.atTime(LocalTime.of(9, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();

        appointmentService.book(new AppointmentBookRequest(1L, 3L, startAt, endAt));

        Integer appointmentsBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments", Integer.class);
        Integer auditBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM audit_log", Integer.class);

        OffsetDateTime overlapStart = futureTuesday.atTime(LocalTime.of(9, 15)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime overlapEnd = futureTuesday.atTime(LocalTime.of(9, 45)).atZone(CLINIC_ZONE).toOffsetDateTime();

        assertThatThrownBy(() -> appointmentService.book(new AppointmentBookRequest(2L, 3L, overlapStart, overlapEnd)))
                .isInstanceOf(DataAccessException.class);

        Integer appointmentsAfter = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM appointments", Integer.class);
        Integer auditAfter = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM audit_log", Integer.class);

        assertThat(appointmentsAfter).isEqualTo(appointmentsBefore);
        assertThat(auditAfter).isEqualTo(auditBefore);
    }

    @Test
    @DisplayName("Триггер смен: прямой INSERT в БД вне графика смены отбивается с ошибкой P0001")
    void testScheduleTriggerDirectInsert() {
        LocalDate futureMonday = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .plusWeeks(16);
        OffsetDateTime nightStart = futureMonday.atTime(LocalTime.of(3, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime nightEnd = futureMonday.atTime(LocalTime.of(3, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO appointments (patient_id, employee_id, room_id, start_at, end_at, status)
                VALUES (1, 3, 1, ?, ?, 'SCHEDULED')
                """, nightStart, nightEnd))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("не попадает в активную смену");
    }

    @Test
    @DisplayName("Пакетный импорт CSV: валидные строки сохраняются, ошибочные возвращаются в отчёте")
    void testBatchImportCsv() {
        String csvContent = """
                employeeLogin,roomNumber,dayOfWeek,startTime,endTime
                doctor_ivanov,101,6,15:00,18:00
                doctor_ivanov,999,6,15:00,18:00
                doctor_ivanov,101,6,19:00,17:00
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "test.csv",
                "text/csv",
                csvContent.getBytes(StandardCharsets.UTF_8)
        );

        try {
            ScheduleBatchImportResponse response = scheduleImportService.importCsv(file);

            assertThat(response.totalRows()).isEqualTo(3);
            assertThat(response.importedCount()).isEqualTo(1);
            assertThat(response.failedCount()).isEqualTo(2);
            assertThat(response.errors()).hasSize(2);
        } finally {
            jdbcTemplate.update("DELETE FROM doctor_schedules WHERE employee_id = 3 AND day_of_week = 6");
        }
    }

    @Test
    @DisplayName("Аналитические отчёты: загрузка кабинетов и пиковые часы")
    void testSchedulingAnalytics() {
        LocalDate from = LocalDate.now(CLINIC_ZONE).minusMonths(4);
        LocalDate to = LocalDate.now(CLINIC_ZONE).plusMonths(1);

        List<RoomUtilizationResponse> roomsReport = analyticsService.getRoomUtilization(from, to, 0);
        assertThat(roomsReport).isNotEmpty();
        assertThat(roomsReport.stream().anyMatch(r -> "203".equals(r.roomNumber()))).isTrue();

        List<PeakLoadResponse> peakHours = analyticsService.getPeakHoursBySpecialization(from, to, 1);
        assertThat(peakHours).isNotEmpty();
        assertThat(peakHours.get(0).peakRank()).isEqualTo(1);
        assertThat(peakHours.get(0).shareInSpecializationPercent()).isNotNull();
    }
}