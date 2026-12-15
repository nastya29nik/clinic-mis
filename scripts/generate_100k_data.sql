BEGIN;

DO $$
BEGIN
    IF current_database() !~ '^clinic_benchmark(_[a-z0-9]+)?$' THEN
        RAISE EXCEPTION 'Для генерации нужна отдельная база clinic_benchmark';
    END IF;
    IF EXISTS (SELECT 1 FROM employees WHERE login = 'bench_doctor_1') THEN
        RAISE EXCEPTION 'Нагрузочные данные уже загружены';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM specializations) OR NOT EXISTS (SELECT 1 FROM services WHERE is_active) THEN
        RAISE EXCEPTION 'Сначала примените миграции с начальным наполнением';
    END IF;
END;
$$;

INSERT INTO rooms (room_number, floor, purpose)
SELECT 'B' || n, 1 + (n - 1) % 3, 'Кабинет для нагрузочного набора'
FROM generate_series(1, 20) AS n;

WITH specialties AS (
    SELECT array_agg(id ORDER BY id) AS ids FROM specializations
)
INSERT INTO employees (specialization_id, full_name, login, password_hash, phone, role)
SELECT ids[1 + (n - 1) % cardinality(ids)],
       'Врач нагрузочного набора ' || n,
       'bench_doctor_' || n,
       crypt(gen_random_uuid()::text, gen_salt('bf')),
       '+7971' || lpad(n::text, 7, '0'),
       'DOCTOR'
FROM generate_series(1, 20) AS n
CROSS JOIN specialties;

CREATE TEMP TABLE benchmark_doctors ON COMMIT DROP AS
SELECT n AS number, e.id AS employee_id, r.id AS room_id
FROM generate_series(1, 20) AS n
JOIN employees e ON e.login = 'bench_doctor_' || n
JOIN rooms r ON r.room_number = 'B' || n;

INSERT INTO doctor_schedules (employee_id, room_id, day_of_week, start_time, end_time)
SELECT doctor.employee_id, doctor.room_id, weekday, TIME '09:00', TIME '17:00'
FROM benchmark_doctors doctor
CROSS JOIN generate_series(1, 5) AS weekday;

CREATE TEMP TABLE benchmark_patients ON COMMIT DROP AS
WITH patients_created AS (
    INSERT INTO patients (full_name, birth_date, phone, insurance_policy)
    SELECT 'Пациент нагрузочного набора ' || n,
           DATE '1950-01-01' + (n * 17) % 20000,
           '+7970' || lpad(n::text, 7, '0'),
           'BENCH-' || n
    FROM generate_series(1, 10000) AS n
    RETURNING id, insurance_policy
)
SELECT id AS patient_id, substring(insurance_policy FROM 7)::integer AS number
FROM patients_created;

CREATE TEMP TABLE benchmark_appointments ON COMMIT DROP AS
WITH visit_numbers AS (
    SELECT n, n % 96000 AS period_offset
    FROM generate_series(0, 99999) AS n
), visit_days AS (
    SELECT n, period_offset, period_offset / 320 AS workday,
           CASE WHEN n < 96000 THEN DATE '2023-01-02' ELSE DATE '2030-01-07' END AS period_start
    FROM visit_numbers
), visit_slots AS (
    SELECT n, period_offset, workday,
           ((period_start + (workday / 5) * 7 + workday % 5) + TIME '09:00'
             + ((period_offset / 20) % 16) * INTERVAL '30 minutes') AT TIME ZONE 'Europe/Moscow' AS slot_start
    FROM visit_days
), appointments_created AS (
    INSERT INTO appointments (patient_id, employee_id, room_id, start_at, end_at, status, created_at)
    SELECT patient.patient_id, doctor.employee_id, doctor.room_id,
           slot.slot_start, slot.slot_start + INTERVAL '30 minutes',
           CASE
               WHEN slot.n >= 96000 THEN 'SCHEDULED'
               WHEN slot.n % 19 = 0 THEN 'CANCELLED'
               WHEN slot.n % 23 = 0 THEN 'NO_SHOW'
               ELSE 'COMPLETED'
           END,
           slot.slot_start - INTERVAL '7 days'
    FROM visit_slots slot
    JOIN benchmark_doctors doctor ON doctor.number = 1 + slot.period_offset % 20
    JOIN benchmark_patients patient ON patient.number = 1 + (slot.n + slot.workday) % 10000
    RETURNING id, employee_id, start_at, end_at, status
)
SELECT id, end_at, status, row_number() OVER (ORDER BY start_at, employee_id) AS number
FROM appointments_created;

INSERT INTO medical_records (appointment_id, complaints, objective_status, diagnosis_text, created_at)
SELECT id, 'Плановый или повторный приём', 'Состояние удовлетворительное',
       (ARRAY['ОРВИ', 'Гипертония', 'Аллергия', 'Мигрень', 'Плановый осмотр'])[1 + (number % 5)::integer],
       end_at
FROM benchmark_appointments
WHERE status = 'COMPLETED';

CREATE TEMP TABLE benchmark_invoices ON COMMIT DROP AS
WITH invoices_created AS (
    INSERT INTO invoices (appointment_id, created_at)
    SELECT id, end_at
    FROM benchmark_appointments
    WHERE (status = 'COMPLETED' AND number % 11 <> 0)
       OR (status = 'CANCELLED' AND number % 4 = 0)
    RETURNING id, appointment_id
)
SELECT invoice.id, appointment.number, appointment.status, appointment.end_at
FROM invoices_created invoice
JOIN benchmark_appointments appointment ON appointment.id = invoice.appointment_id;

-- Set-based recalculation for this bulk load. The trigger is restored in the same transaction.
ALTER TABLE invoice_items DISABLE TRIGGER trg_recalculate_invoice_total;

WITH active_services AS (
    SELECT id, base_price, row_number() OVER (ORDER BY id) AS number, COUNT(*) OVER () AS service_count
    FROM services
    WHERE is_active
)
INSERT INTO invoice_items (invoice_id, service_id, price_at_moment, quantity)
SELECT invoice.id, service.id,
       ROUND(service.base_price * (1 - (invoice.number % 3) * 0.05), 2),
       1 + ((invoice.number + item_number) % 5 = 0)::integer
FROM benchmark_invoices invoice
CROSS JOIN LATERAL generate_series(1, 1 + (invoice.number % 3)::integer) AS item_number
JOIN active_services service ON service.number = 1 + (invoice.number + item_number) % service.service_count;

WITH totals AS (
    SELECT item.invoice_id, SUM(item.price_at_moment * item.quantity) AS amount
    FROM invoice_items item
    JOIN benchmark_invoices invoice ON invoice.id = item.invoice_id
    GROUP BY item.invoice_id
), states AS (
    SELECT id, end_at, number,
           CASE
               WHEN status = 'CANCELLED' THEN 'CANCELLED'
               WHEN number % 5 <> 0 THEN 'PAID'
               ELSE 'UNPAID'
           END AS invoice_status
    FROM benchmark_invoices
)
UPDATE invoices inv
SET total_amount = totals.amount,
    status = states.invoice_status,
    payment_method = CASE WHEN states.invoice_status = 'PAID'
                          THEN (ARRAY['CARD', 'CASH', 'ONLINE'])[1 + (states.number % 3)::integer] END,
    paid_at = CASE WHEN states.invoice_status = 'PAID' THEN states.end_at + INTERVAL '30 minutes' END
FROM totals
JOIN states ON states.id = totals.invoice_id
WHERE inv.id = totals.invoice_id;

ALTER TABLE invoice_items ENABLE TRIGGER trg_recalculate_invoice_total;

REFRESH MATERIALIZED VIEW mv_monthly_revenue;

COMMIT;

ANALYZE;
