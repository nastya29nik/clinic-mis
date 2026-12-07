CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Специализации
INSERT INTO specializations (name, description) VALUES
                                                    ('Терапия', 'Первичная диагностика и лечение общих заболеваний'),
                                                    ('Кардиология', 'Диагностика и лечение заболеваний сердечно-сосудистой системы'),
                                                    ('Неврология', 'Заболевания центральной и периферической нервной системы'),
                                                    ('УЗИ-диагностика', 'Ультразвуковое исследование органов и тканей'),
                                                    ('Офтальмология', 'Диагностика и коррекция нарушений зрения');

-- 2. Кабинеты
INSERT INTO rooms (room_number, floor, purpose) VALUES
                                                    ('101', 1, 'Кабинет терапевта'),
                                                    ('102', 1, 'Кабинет УЗИ-диагностики'),
                                                    ('201', 2, 'Кабинет кардиолога'),
                                                    ('202', 2, 'Кабинет невролога'),
                                                    ('203', 2, 'Кабинет офтальмолога');

-- 3. Сотрудники
INSERT INTO employees (specialization_id, full_name, login, password_hash, phone, role) VALUES
                                                                                            (NULL, 'Смирнова Анна Сергеевна',   'admin',          crypt('admin123',  gen_salt('bf', 10)), '+79001110001', 'ADMIN'),
                                                                                            (2,    'Волков Дмитрий Олегович',   'chief',          crypt('chief123',  gen_salt('bf', 10)), '+79001110002', 'CHIEF_DOCTOR'),
                                                                                            (1,    'Иванов Иван Петрович',      'doctor_ivanov',  crypt('doctor123', gen_salt('bf', 10)), '+79001110003', 'DOCTOR'),
                                                                                            (2,    'Петрова Мария Алексеевна',  'doctor_petrova', crypt('doctor123', gen_salt('bf', 10)), '+79001110004', 'DOCTOR'),
                                                                                            (3,    'Сидоров Алексей Викторович','doctor_sidorov', crypt('doctor123', gen_salt('bf', 10)), '+79001110005', 'DOCTOR'),
                                                                                            (4,    'Козлова Елена Дмитриевна',  'doctor_kozlova', crypt('doctor123', gen_salt('bf', 10)), '+79001110006', 'DOCTOR');

-- 4. Графики смен
INSERT INTO doctor_schedules (employee_id, room_id, day_of_week, start_time, end_time)
SELECT e.id, r.id, d.day_of_week, s.start_time, s.end_time
FROM (VALUES
          ('doctor_ivanov',  '101', TIME '09:00', TIME '15:00'),
          ('doctor_petrova', '201', TIME '09:00', TIME '15:00'),
          ('doctor_sidorov', '202', TIME '10:00', TIME '16:00'),
          ('doctor_kozlova', '102', TIME '09:00', TIME '14:00')
     ) AS s(login, room_number, start_time, end_time)
         JOIN employees e ON e.login = s.login
         JOIN rooms r ON r.room_number = s.room_number
         CROSS JOIN generate_series(1, 5) AS d(day_of_week);

-- 5. Услуги
INSERT INTO services (name, category, base_price, description) VALUES
                                                                   ('Первичный приём терапевта',    'Консультации', 2000.00, 'Осмотр, сбор анамнеза, назначение обследований'),
                                                                   ('Повторный приём терапевта',    'Консультации', 1500.00, 'Коррекция терапии по результатам анализов'),
                                                                   ('Первичный приём кардиолога',   'Консультации', 2800.00, 'Консультация кардиолога с оценкой рисков'),
                                                                   ('ЭКГ с расшифровкой',           'Диагностика',  1200.00, 'Электрокардиограмма в 12 отведениях'),
                                                                   ('УЗИ органов брюшной полости',  'Диагностика',  2500.00, 'Комплексное ультразвуковое исследование'),
                                                                   ('Первичный приём невролога',    'Консультации', 2600.00, 'Неврологический осмотр и план лечения'),
                                                                   ('Общий анализ крови',           'Лаборатория',   750.00, 'Клинический анализ крови с лейкоформулой');

-- 6. 200 пациентов
INSERT INTO patients (full_name, birth_date, phone, insurance_policy, snils)
SELECT
    'Пациент Тестовый №' || g,
    DATE '1965-01-01' + ((g * 47) % 14000) * INTERVAL '1 day',
    '+7916' || LPAD(g::text, 7, '0'),
    'POL-' || LPAD((100000 + g)::text, 8, '0'),
    LPAD((100 + (g / 10))::text, 3, '0') || '-000-' || LPAD((g % 1000)::text, 3, '0') || ' 00'
FROM generate_series(1, 200) AS g;

-- 7. 400 записей на приём
WITH slots AS (
    SELECT
        g,
        ((g - 1) % 200) + 1 AS patient_id,
    (ARRAY[
    (SELECT id FROM employees WHERE login = 'doctor_ivanov'),
    (SELECT id FROM employees WHERE login = 'doctor_petrova'),
    (SELECT id FROM employees WHERE login = 'doctor_sidorov'),
    (SELECT id FROM employees WHERE login = 'doctor_kozlova')
    ])[((g - 1) % 4) + 1] AS employee_id,
    (g - 1) / 4 AS slot_idx
FROM generate_series(1, 400) AS g
    )
INSERT INTO appointments (patient_id, employee_id, start_at, end_at, status)
SELECT
    patient_id,
    employee_id,
    CASE
        WHEN g BETWEEN 321 AND 360 THEN
            date_trunc('week', CURRENT_DATE)::timestamptz
            + INTERVAL '7 days'
            + (((slot_idx - 80) / 4) / 5) * INTERVAL '7 days'
            + (((slot_idx - 80) / 4) % 5) * INTERVAL '1 day'
            + (10 + (slot_idx % 4)) * INTERVAL '1 hour'
        ELSE
            date_trunc('week', CURRENT_DATE)::timestamptz
            - INTERVAL '12 weeks'
            + ((slot_idx / 4) / 5) * INTERVAL '7 days'
            + ((slot_idx / 4) % 5) * INTERVAL '1 day'
            + (10 + (slot_idx % 4)) * INTERVAL '1 hour'
END AS start_at,
    CASE
        WHEN g BETWEEN 321 AND 360 THEN
            date_trunc('week', CURRENT_DATE)::timestamptz
            + INTERVAL '7 days'
            + (((slot_idx - 80) / 4) / 5) * INTERVAL '7 days'
            + (((slot_idx - 80) / 4) % 5) * INTERVAL '1 day'
            + (10 + (slot_idx % 4)) * INTERVAL '1 hour'
            + INTERVAL '30 minutes'
        ELSE
            date_trunc('week', CURRENT_DATE)::timestamptz
            - INTERVAL '12 weeks'
            + ((slot_idx / 4) / 5) * INTERVAL '7 days'
            + ((slot_idx / 4) % 5) * INTERVAL '1 day'
            + (10 + (slot_idx % 4)) * INTERVAL '1 hour'
            + INTERVAL '30 minutes'
END AS end_at,
    CASE
        WHEN g <= 320 THEN 'COMPLETED'
        WHEN g <= 360 THEN 'SCHEDULED'
        ELSE 'CANCELLED'
END AS status
FROM slots;

-- 8. Протоколы осмотра для всех завершённых визитов
INSERT INTO medical_records (appointment_id, complaints, anamnesis, objective_status, diagnosis_text, recommendations, created_at)
SELECT
    a.id,
    'Жалобы на периодическую усталость и дискомфорт (визит №' || a.id || ')',
    'Считает себя больным в течение 5 дней',
    'Состояние удовлетворительное, АД 120/80 мм рт. ст., ЧСС 72 уд/мин',
    (ARRAY['J06.9 ОРВИ', 'I10 Эссенциальная гипертензия', 'M54.5 Боль внизу спины', 'Z00.0 Профилактический осмотр'])[((a.id - 1) % 4) + 1],
    'Соблюдение режима, контрольный осмотр при ухудшении самочувствия',
    a.end_at
FROM appointments a
WHERE a.status = 'COMPLETED';

-- 9. Счета для завершённых визитов
INSERT INTO invoices (appointment_id, total_amount, status, created_at)
SELECT a.id, 0, 'UNPAID', a.end_at
FROM appointments a
WHERE a.status = 'COMPLETED';

-- 10. Позиции счетов
INSERT INTO invoice_items (invoice_id, service_id, price_at_moment, quantity)
SELECT
    inv.id,
    s.id,
    s.base_price,
    1
FROM invoices inv
         JOIN services s ON s.id = ((inv.id - 1) % 7) + 1;

INSERT INTO invoice_items (invoice_id, service_id, price_at_moment, quantity)
SELECT
    inv.id,
    s.id,
    s.base_price,
    1
FROM invoices inv
         JOIN services s ON s.id = 7
WHERE inv.id % 3 = 0 AND ((inv.id - 1) % 7) + 1 <> 7;

WITH sums AS (
    SELECT invoice_id, SUM(price_at_moment * quantity) AS calc_total
    FROM invoice_items
    GROUP BY invoice_id
)
UPDATE invoices inv
SET
    total_amount = sums.calc_total,
    status = CASE WHEN inv.id % 7 = 0 THEN 'UNPAID' ELSE 'PAID' END,
    payment_method = CASE
                         WHEN inv.id % 7 = 0 THEN NULL
                         ELSE (ARRAY['CARD', 'CASH', 'ONLINE'])[(inv.id % 3) + 1]
        END,
    paid_at = CASE
                  WHEN inv.id % 7 = 0 THEN NULL
                  ELSE inv.created_at + INTERVAL '20 minutes'
END
FROM sums
WHERE inv.id = sums.invoice_id;