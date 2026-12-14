package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.dto.PeakLoadResponse;
import com.clinic.mis.scheduling.dto.RoomUtilizationResponse;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class SchedulingAnalyticsRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public SchedulingAnalyticsRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<RoomUtilizationResponse> getRoomUtilization(LocalDate dateFrom,
                                                            LocalDate dateTo,
                                                            long minPlannedMinutes) {
        String sql = """
                WITH calendar_days AS (
                    SELECT d::date AS work_date,
                           EXTRACT(ISODOW FROM d)::int AS day_of_week
                    FROM generate_series(
                        CAST(:dateFrom AS timestamp),
                        CAST(:dateTo AS timestamp),
                        INTERVAL '1 day'
                    ) AS d
                ),
                scheduled_days AS (
                    SELECT
                        ds.room_id,
                        EXTRACT(EPOCH FROM (ds.end_time - ds.start_time)) / 60.0 AS shift_minutes
                    FROM calendar_days cd
                    JOIN doctor_schedules ds ON ds.day_of_week = cd.day_of_week
                ),
                planned_capacity AS (
                    SELECT
                        r.id          AS room_id,
                        r.room_number AS room_number,
                        r.floor       AS floor,
                        r.purpose     AS purpose,
                        r.is_active   AS is_active,
                        COALESCE(ROUND(SUM(sd.shift_minutes)), 0)::bigint AS planned_minutes
                    FROM rooms r
                    LEFT JOIN scheduled_days sd ON sd.room_id = r.id
                    GROUP BY r.id, r.room_number, r.floor, r.purpose, r.is_active
                    HAVING COALESCE(ROUND(SUM(sd.shift_minutes)), 0) >= :minPlannedMinutes
                ),
                actual_usage AS (
                    SELECT
                        a.room_id,
                        COUNT(*) AS total_appointments,
                        COUNT(*) FILTER (WHERE a.status = 'CANCELLED') AS cancelled_appointments,
                        COALESCE(
                            ROUND(
                                SUM(EXTRACT(EPOCH FROM (a.end_at - a.start_at)) / 60.0)
                                FILTER (WHERE a.status IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED'))
                            ),
                            0
                        )::bigint AS booked_minutes
                    FROM appointments a
                    WHERE a.start_at >= (CAST(:dateFrom AS timestamp) AT TIME ZONE 'Europe/Moscow')
                      AND a.start_at <  ((CAST(:dateTo AS timestamp) + INTERVAL '1 day') AT TIME ZONE 'Europe/Moscow')
                    GROUP BY a.room_id
                )
                SELECT
                    pc.room_id,
                    pc.room_number,
                    pc.floor,
                    pc.purpose,
                    pc.is_active,
                    pc.planned_minutes,
                    COALESCE(au.booked_minutes, 0)         AS booked_minutes,
                    COALESCE(au.total_appointments, 0)     AS total_appointments,
                    COALESCE(au.cancelled_appointments, 0) AS cancelled_appointments,
                    CASE
                        WHEN pc.planned_minutes > 0
                        THEN ROUND(COALESCE(au.booked_minutes, 0) * 100.0 / pc.planned_minutes, 2)
                        ELSE 0.00
                    END AS utilization_percent,
                    CASE
                        WHEN COALESCE(au.total_appointments, 0) > 0
                        THEN ROUND(au.cancelled_appointments * 100.0 / au.total_appointments, 2)
                        ELSE 0.00
                    END AS cancellation_rate_percent
                FROM planned_capacity pc
                LEFT JOIN actual_usage au ON au.room_id = pc.room_id
                ORDER BY utilization_percent DESC, pc.room_id ASC
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("dateFrom", dateFrom)
                .addValue("dateTo", dateTo)
                .addValue("minPlannedMinutes", minPlannedMinutes);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new RoomUtilizationResponse(
                rs.getLong("room_id"),
                rs.getString("room_number"),
                rs.getInt("floor"),
                rs.getString("purpose"),
                rs.getBoolean("is_active"),
                rs.getLong("planned_minutes"),
                rs.getLong("booked_minutes"),
                rs.getLong("total_appointments"),
                rs.getLong("cancelled_appointments"),
                rs.getBigDecimal("utilization_percent"),
                rs.getBigDecimal("cancellation_rate_percent")
        ));
    }

    public List<PeakLoadResponse> getPeakHoursBySpecialization(LocalDate dateFrom,
                                                               LocalDate dateTo,
                                                               long minVisits) {
        String sql = """
                WITH hourly_stats AS (
                    SELECT
                        sp.id   AS specialization_id,
                        sp.name AS specialization_name,
                        EXTRACT(ISODOW FROM (a.start_at AT TIME ZONE 'Europe/Moscow'))::int AS day_of_week,
                        EXTRACT(HOUR   FROM (a.start_at AT TIME ZONE 'Europe/Moscow'))::int AS hour_of_day,
                        COUNT(*) AS total_visits,
                        COUNT(*) FILTER (WHERE a.status = 'COMPLETED') AS completed_visits,
                        COUNT(*) FILTER (WHERE a.status = 'CANCELLED') AS cancelled_visits
                    FROM appointments a
                    JOIN employees e        ON e.id = a.employee_id
                    JOIN specializations sp ON sp.id = e.specialization_id
                    WHERE a.start_at >= (CAST(:dateFrom AS timestamp) AT TIME ZONE 'Europe/Moscow')
                      AND a.start_at <  ((CAST(:dateTo AS timestamp) + INTERVAL '1 day') AT TIME ZONE 'Europe/Moscow')
                    GROUP BY sp.id, sp.name, day_of_week, hour_of_day
                    HAVING COUNT(*) >= :minVisits
                )
                SELECT
                    specialization_id,
                    specialization_name,
                    day_of_week,
                    hour_of_day,
                    total_visits,
                    completed_visits,
                    cancelled_visits,
                    ROUND(
                        total_visits * 100.0 / SUM(total_visits) OVER (PARTITION BY specialization_id),
                        2
                    ) AS share_in_specialization_percent,
                    RANK() OVER (
                        PARTITION BY specialization_id
                        ORDER BY total_visits DESC, completed_visits DESC
                    )::int AS peak_rank
                FROM hourly_stats
                ORDER BY specialization_id ASC, peak_rank ASC, day_of_week ASC, hour_of_day ASC
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("dateFrom", dateFrom)
                .addValue("dateTo", dateTo)
                .addValue("minVisits", minVisits);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new PeakLoadResponse(
                rs.getLong("specialization_id"),
                rs.getString("specialization_name"),
                rs.getInt("day_of_week"),
                rs.getInt("hour_of_day"),
                rs.getLong("total_visits"),
                rs.getLong("completed_visits"),
                rs.getLong("cancelled_visits"),
                rs.getBigDecimal("share_in_specialization_percent"),
                rs.getInt("peak_rank")
        ));
    }
}