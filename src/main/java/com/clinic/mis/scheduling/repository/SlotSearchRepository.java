package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.dto.AvailableSlotResponse;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Repository
public class SlotSearchRepository {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Europe/Moscow");
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public SlotSearchRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<AvailableSlotResponse> findAvailableSlots(LocalDate dateFrom,
                                                          LocalDate dateTo,
                                                          Long employeeId,
                                                          Long specializationId,
                                                          int slotMinutes) {
        StringBuilder sql = new StringBuilder("""
                WITH calendar_days AS (
                    SELECT d::date AS work_date,
                           EXTRACT(ISODOW FROM d)::int AS day_of_week
                    FROM generate_series(
                        CAST(:dateFrom AS timestamp),
                        CAST(:dateTo AS timestamp),
                        INTERVAL '1 day'
                    ) AS d
                ),
                raw_slots AS (
                    SELECT
                        e.id          AS employee_id,
                        e.full_name   AS employee_name,
                        sp.id         AS specialization_id,
                        sp.name       AS specialization_name,
                        r.id          AS room_id,
                        r.room_number AS room_number,
                        ((cd.work_date + ds.start_time) AT TIME ZONE 'Europe/Moscow') AS shift_start,
                        ((cd.work_date + ds.end_time)   AT TIME ZONE 'Europe/Moscow') AS shift_end
                    FROM calendar_days cd
                    JOIN doctor_schedules ds ON ds.day_of_week = cd.day_of_week
                    JOIN employees e ON e.id = ds.employee_id AND e.is_active = TRUE
                    JOIN rooms r ON r.id = ds.room_id AND r.is_active = TRUE
                    LEFT JOIN specializations sp ON sp.id = e.specialization_id
                    WHERE 1 = 1
                """);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("dateFrom", dateFrom)
                .addValue("dateTo", dateTo)
                .addValue("slotMinutes", slotMinutes);

        if (employeeId != null) {
            sql.append(" AND e.id = :employeeId ");
            params.addValue("employeeId", employeeId);
        }
        if (specializationId != null) {
            sql.append(" AND sp.id = :specializationId ");
            params.addValue("specializationId", specializationId);
        }

        sql.append("""
                ),
                generated_slots AS (
                    SELECT
                        rs.employee_id,
                        rs.employee_name,
                        rs.specialization_id,
                        rs.specialization_name,
                        rs.room_id,
                        rs.room_number,
                        slot_start,
                        slot_start + make_interval(mins => :slotMinutes) AS slot_end
                    FROM raw_slots rs
                    CROSS JOIN LATERAL generate_series(
                        rs.shift_start,
                        rs.shift_end - make_interval(mins => :slotMinutes),
                        make_interval(mins => :slotMinutes)
                    ) AS slot_start
                    WHERE slot_start > NOW()
                )
                SELECT
                    gs.employee_id,
                    gs.employee_name,
                    gs.specialization_id,
                    gs.specialization_name,
                    gs.room_id,
                    gs.room_number,
                    gs.slot_start,
                    gs.slot_end
                FROM generated_slots gs
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM appointments a
                    WHERE a.employee_id = gs.employee_id
                      AND a.status <> 'CANCELLED'
                      AND tstzrange(a.start_at, a.end_at, '[)') && tstzrange(gs.slot_start, gs.slot_end, '[)')
                )
                ORDER BY gs.slot_start ASC, gs.employee_id ASC
                """);

        return jdbcTemplate.query(
                sql.toString(),
                params,
                (rs, rowNum) -> new AvailableSlotResponse(
                        rs.getLong("employee_id"),
                        rs.getString("employee_name"),
                        rs.getObject("specialization_id", Long.class),
                        rs.getString("specialization_name"),
                        rs.getLong("room_id"),
                        rs.getString("room_number"),
                        rs.getObject("slot_start", OffsetDateTime.class).atZoneSameInstant(CLINIC_ZONE).toOffsetDateTime(),
                        rs.getObject("slot_end", OffsetDateTime.class).atZoneSameInstant(CLINIC_ZONE).toOffsetDateTime()
                )
        );
    }
}
