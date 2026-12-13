ALTER TABLE appointments
    ADD COLUMN room_id BIGINT;

UPDATE appointments a
SET room_id = ds.room_id
    FROM doctor_schedules ds
WHERE a.employee_id = ds.employee_id
  AND EXTRACT(ISODOW FROM (a.start_at AT TIME ZONE 'Europe/Moscow'))::integer = ds.day_of_week
  AND (a.start_at AT TIME ZONE 'Europe/Moscow')::time >= ds.start_time
  AND (a.end_at   AT TIME ZONE 'Europe/Moscow')::time <= ds.end_time;

UPDATE appointments a
SET room_id = (
    SELECT ds.room_id
    FROM doctor_schedules ds
    WHERE ds.employee_id = a.employee_id
    ORDER BY ds.id ASC
    LIMIT 1
    )
WHERE a.room_id IS NULL;

ALTER TABLE appointments
    ALTER COLUMN room_id SET NOT NULL;

ALTER TABLE appointments
    ADD CONSTRAINT fk_appointments_room
        FOREIGN KEY (room_id) REFERENCES rooms(id)
            ON DELETE RESTRICT ON UPDATE CASCADE;

ALTER TABLE appointments
    ADD CONSTRAINT excl_room_appointment_overlap
    EXCLUDE USING gist (
        room_id WITH =,
        tstzrange(start_at, end_at, '[)') WITH &&
    ) WHERE (status <> 'CANCELLED');

CREATE OR REPLACE FUNCTION check_appointment_within_schedule()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
v_local_start     TIMESTAMP;
    v_local_end       TIMESTAMP;
    v_day_of_week     INTEGER;
    v_matched_room_id BIGINT;
BEGIN
    IF NEW.status = 'CANCELLED' THEN
        RETURN NEW;
END IF;

    IF TG_OP = 'UPDATE'
       AND OLD.employee_id IS NOT DISTINCT FROM NEW.employee_id
       AND OLD.room_id     IS NOT DISTINCT FROM NEW.room_id
       AND OLD.start_at    IS NOT DISTINCT FROM NEW.start_at
       AND OLD.end_at      IS NOT DISTINCT FROM NEW.end_at
       AND OLD.status <> 'CANCELLED' THEN
        RETURN NEW;
END IF;

    v_local_start := NEW.start_at AT TIME ZONE 'Europe/Moscow';
    v_local_end   := NEW.end_at   AT TIME ZONE 'Europe/Moscow';

    IF v_local_start::date <> v_local_end::date THEN
        RAISE EXCEPTION 'Визит не может переходить через полночь (% - %)', v_local_start, v_local_end
            USING ERRCODE = 'P0001';
END IF;

    v_day_of_week := EXTRACT(ISODOW FROM v_local_start)::integer;

SELECT ds.room_id
INTO v_matched_room_id
FROM doctor_schedules ds
         JOIN employees e ON e.id = ds.employee_id
         JOIN rooms r     ON r.id = ds.room_id
WHERE ds.employee_id = NEW.employee_id
  AND e.is_active = TRUE
  AND r.is_active = TRUE
  AND ds.day_of_week = v_day_of_week
  AND v_local_start::time >= ds.start_time
      AND v_local_end::time   <= ds.end_time
      AND (NEW.room_id IS NULL OR ds.room_id = NEW.room_id)
    LIMIT 1;

IF v_matched_room_id IS NULL THEN
        RAISE EXCEPTION 'Время приёма (% - %, день недели %, кабинет id=%) не попадает в активную смену врача id=%',
            v_local_start::time, v_local_end::time, v_day_of_week, NEW.room_id, NEW.employee_id
            USING ERRCODE = 'P0001';
END IF;

    NEW.room_id := v_matched_room_id;
RETURN NEW;
END;
$$;