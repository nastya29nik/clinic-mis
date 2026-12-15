\set ON_ERROR_STOP on
\set date_from 2023-11-06
\set date_to 2023-11-12
\set min_planned_minutes 1
\set service_limit 5

DO $$
BEGIN
    IF current_database() !~ '^clinic_benchmark(_[a-z0-9]+)?$' THEN
        RAISE EXCEPTION 'Замеры выполняются в отдельной базе clinic_benchmark';
    END IF;
END;
$$;

-- Parameters for the production queries and write measurements.
SELECT id AS patient_id FROM patients WHERE phone = '+79700000001'
\gset
SELECT inv.id AS unpaid_invoice_id, MIN(item.id) AS unpaid_item_id
FROM invoices inv
JOIN invoice_items item ON item.invoice_id = inv.id
WHERE inv.status = 'UNPAID'
GROUP BY inv.id
ORDER BY inv.id DESC
LIMIT 1
\gset

\echo room_utilization
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
WITH calendar_days AS (
    SELECT d::date AS work_date,
           EXTRACT(ISODOW FROM d)::int AS day_of_week
    FROM generate_series(
        CAST(:'date_from' AS timestamp),
        CAST(:'date_to' AS timestamp),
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
    HAVING COALESCE(ROUND(SUM(sd.shift_minutes)), 0) >= :min_planned_minutes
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
    WHERE a.start_at >= (CAST(:'date_from' AS timestamp) AT TIME ZONE 'Europe/Moscow')
      AND a.start_at <  ((CAST(:'date_to' AS timestamp) + INTERVAL '1 day') AT TIME ZONE 'Europe/Moscow')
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
ORDER BY utilization_percent DESC, pc.room_id ASC;

\echo patient_visit_history
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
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
WHERE a.patient_id = :patient_id
  AND a.status <> 'CANCELLED'
ORDER BY a.start_at ASC;

\echo specialization_revenue
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
WITH paid_invoices AS (
    SELECT inv.id AS invoice_id, employee.specialization_id, inv.total_amount
    FROM invoices inv
    JOIN appointments appointment ON appointment.id = inv.appointment_id
    JOIN employees employee ON employee.id = appointment.employee_id
    WHERE inv.status = 'PAID'
      AND inv.paid_at >= (CAST(:'date_from' AS timestamp) AT TIME ZONE 'Europe/Moscow')
      AND inv.paid_at < ((CAST(:'date_to' AS timestamp) + INTERVAL '1 day') AT TIME ZONE 'Europe/Moscow')
), invoice_totals AS (
    SELECT specialization_id, COUNT(*) AS paid_invoice_count,
           ROUND(AVG(total_amount), 2) AS average_check
    FROM paid_invoices
    GROUP BY specialization_id
), service_totals AS (
    SELECT paid.specialization_id, item.service_id,
           SUM(item.quantity) AS service_quantity,
           SUM(item.price_at_moment * item.quantity) AS service_revenue
    FROM paid_invoices paid
    JOIN invoice_items item ON item.invoice_id = paid.invoice_id
    GROUP BY paid.specialization_id, item.service_id
    HAVING SUM(item.price_at_moment * item.quantity) > 0
), ranked_services AS (
    SELECT specialization_id, service_id, service_quantity, service_revenue,
           ROW_NUMBER() OVER (
               PARTITION BY specialization_id ORDER BY service_revenue DESC, service_id
           ) AS service_rank
    FROM service_totals
), report_specializations AS (
    SELECT id AS specialization_id, name AS specialization_name
    FROM specializations
    UNION ALL
    SELECT NULL, 'Без специализации'
    WHERE EXISTS (SELECT 1 FROM invoice_totals WHERE specialization_id IS NULL)
)
SELECT spec.specialization_id, spec.specialization_name,
       COALESCE(totals.paid_invoice_count, 0) AS paid_invoice_count, totals.average_check,
       ranked.service_rank, ranked.service_id, service.name AS service_name,
       ranked.service_quantity, ranked.service_revenue
FROM report_specializations spec
LEFT JOIN invoice_totals totals ON totals.specialization_id IS NOT DISTINCT FROM spec.specialization_id
LEFT JOIN ranked_services ranked ON ranked.specialization_id IS NOT DISTINCT FROM spec.specialization_id
                                AND ranked.service_rank <= :service_limit
LEFT JOIN services service ON service.id = ranked.service_id
ORDER BY spec.specialization_id NULLS LAST, ranked.service_rank;

\echo unpaid_invoices
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
SELECT invoice_id, appointment_id, patient_id, patient_name, patient_phone, total_amount, created_at
FROM v_unpaid_invoices
ORDER BY created_at DESC, invoice_id DESC;

\echo insert_invoice_item
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
INSERT INTO invoice_items (invoice_id, service_id, price_at_moment, quantity)
VALUES (:unpaid_invoice_id, 1, 1250.00, 1);
ROLLBACK;

\echo update_invoice_item
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
UPDATE invoice_items SET quantity = quantity + 1 WHERE id = :unpaid_item_id;
ROLLBACK;

\echo update_invoice_payment
BEGIN;
EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)
UPDATE invoices SET status = 'PAID', payment_method = 'CARD', paid_at = NOW()
WHERE id = :unpaid_invoice_id;
ROLLBACK;
