package com.clinic.mis.scheduling;

import com.clinic.mis.TestcontainersConfiguration;
import com.clinic.mis.scheduling.dto.AvailableSlotResponse;
import com.clinic.mis.scheduling.dto.RoomUtilizationResponse;
import com.clinic.mis.scheduling.service.DoctorScheduleService;
import com.clinic.mis.scheduling.service.SchedulingAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchedulingBoundaryAndWebTest {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Europe/Moscow");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DoctorScheduleService scheduleService;

    @Autowired
    private SchedulingAnalyticsService analyticsService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("Безопасность и HTTP-статусы: 401 без входа, 403 врачу, 404 по ID, 200 [] по фильтру")
    void testSecurityAndHttpStatusCodes() throws Exception {
        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/rooms")
                        .with(httpBasic("doctor_ivanov", "doctor123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomNumber":"777","floor":7,"purpose":"Тест"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/scheduling/room-utilization")
                        .with(httpBasic("doctor_ivanov", "doctor123"))
                        .param("dateFrom", "2026-09-01")
                        .param("dateTo", "2026-12-31"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/rooms/999999")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/rooms")
                        .with(httpBasic("admin", "admin123"))
                        .param("floor", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        mockMvc.perform(get("/api/schedules/available-slots")
                        .with(httpBasic("admin", "admin123"))
                        .param("dateFrom", "14.12.26")
                        .param("dateTo", "18.12.26"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Ограничения БД через HTTP: ON DELETE RESTRICT, CHECK роли, пересечение кабинета и пациента")
    void testDatabaseConstraintsThroughHttp() throws Exception {
        mockMvc.perform(delete("/api/specializations/1")
                        .with(httpBasic("admin", "admin123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mockMvc.perform(post("/api/employees")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "specializationId": null,
                                  "fullName": "Тест Без Специализации",
                                  "login": "doc_no_spec",
                                  "password": "password123",
                                  "phone": "+79990001122",
                                  "role": "DOCTOR"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/schedules")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeId": 4,
                                  "roomId": 1,
                                  "dayOfWeek": 1,
                                  "startTime": "10:00:00",
                                  "endTime": "12:00:00"
                                }
                                """))
                .andExpect(status().isConflict());

        LocalDate futureWed = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY))
                .plusWeeks(10);
        OffsetDateTime start = futureWed.atTime(LocalTime.of(11, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime end = futureWed.atTime(LocalTime.of(11, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();

        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "patientId": 15,
                                  "employeeId": 3,
                                  "startAt": "%s",
                                  "endAt": "%s"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "patientId": 15,
                                  "employeeId": 4,
                                  "startAt": "%s",
                                  "endAt": "%s"
                                }
                                """.formatted(start, end)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Граничные случаи бронирования и возврат слота после отмены CANCELLED")
    void testBookingEdgeCasesAndCancelledSlotReuse() throws Exception {
        LocalDate futureThu = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.THURSDAY))
                .plusWeeks(11);
        OffsetDateTime slotStart = futureThu.atTime(LocalTime.of(12, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime slotEnd = futureThu.atTime(LocalTime.of(12, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();

        // 1. Запись в прошлом -> 400
        OffsetDateTime pastStart = OffsetDateTime.now(CLINIC_ZONE).minusDays(1);
        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":1,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(pastStart, pastStart.plusMinutes(30))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":999999,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(slotStart, slotEnd)))
                .andExpect(status().isNotFound());

        MvcResult bookResult = mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":20,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(slotStart, slotEnd)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(bookResult.getResponse().getContentAsString());
        long appointmentId = createdJson.get("id").asLong();

        List<AvailableSlotResponse> slotsAfterBook = scheduleService.findAvailableSlots(futureThu, futureThu, 3L, null, 30);
        assertThat(slotsAfterBook).noneMatch(s -> s.slotStart().toInstant().equals(slotStart.toInstant()));

        jdbcTemplate.update("UPDATE appointments SET status = 'CANCELLED' WHERE id = ?", appointmentId);

        List<AvailableSlotResponse> slotsAfterCancel = scheduleService.findAvailableSlots(futureThu, futureThu, 3L, null, 30);
        assertThat(slotsAfterCancel).anyMatch(s -> s.slotStart().toInstant().equals(slotStart.toInstant()));

        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":21,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(slotStart, slotEnd)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Проверка аналитики: точный расчёт процентов загрузки и отмен на контрольном дне")
    void testAnalyticsExactMathOnControlledDay() throws Exception {
        LocalDate controlledMonday = LocalDate.now(CLINIC_ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .plusWeeks(12);

        OffsetDateTime s1 = controlledMonday.atTime(LocalTime.of(9, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime e1 = controlledMonday.atTime(LocalTime.of(9, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime s2 = controlledMonday.atTime(LocalTime.of(10, 0)).atZone(CLINIC_ZONE).toOffsetDateTime();
        OffsetDateTime e2 = controlledMonday.atTime(LocalTime.of(10, 30)).atZone(CLINIC_ZONE).toOffsetDateTime();

        mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":30,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(s1, e1)))
                .andExpect(status().isCreated());

        MvcResult secondRes = mockMvc.perform(post("/api/appointments")
                        .with(httpBasic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":31,"employeeId":3,"startAt":"%s","endAt":"%s"}
                                """.formatted(s2, e2)))
                .andExpect(status().isCreated())
                .andReturn();

        long secondId = objectMapper.readTree(secondRes.getResponse().getContentAsString()).get("id").asLong();
        jdbcTemplate.update("UPDATE appointments SET status = 'CANCELLED' WHERE id = ?", secondId);

        List<RoomUtilizationResponse> report = analyticsService.getRoomUtilization(controlledMonday, controlledMonday, 0);
        RoomUtilizationResponse room101 = report.stream()
                .filter(r -> "101".equals(r.roomNumber()))
                .findFirst()
                .orElseThrow();

        assertThat(room101.plannedMinutes()).isEqualTo(360L);
        assertThat(room101.bookedMinutes()).isEqualTo(30L);
        assertThat(room101.totalAppointments()).isEqualTo(2L);
        assertThat(room101.cancelledAppointments()).isEqualTo(1L);
        assertThat(room101.utilizationPercent()).isEqualByComparingTo(new BigDecimal("8.33"));
        assertThat(room101.cancellationRatePercent()).isEqualByComparingTo(new BigDecimal("50.00"));
    }
}
