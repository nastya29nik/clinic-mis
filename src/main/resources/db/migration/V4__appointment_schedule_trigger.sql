CREATE OR REPLACE FUNCTION check_appointment_within_schedule()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_local_start TIMESTAMP;
    v_local_end   TIMESTAMP;
    v_day_of_week INTEGER;
BEGIN
    IF NEW.status = 'CANCELLED' THEN
        RETURN NEW;
END IF;

    IF TG_OP = 'UPDATE'
       AND OLD.employee_id IS NOT DISTINCT FROM NEW.employee_id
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

    IF NOT EXISTS (
        SELECT 1
        FROM doctor_schedules ds
        JOIN employees e ON e.id = ds.employee_id
        JOIN rooms r     ON r.id = ds.room_id
        WHERE ds.employee_id = NEW.employee_id
          AND e.is_active = TRUE
          AND r.is_active = TRUE
          AND ds.day_of_week = v_day_of_week
          AND v_local_start::time >= ds.start_time
          AND v_local_end::time   <= ds.end_time
    ) THEN
        RAISE EXCEPTION 'Время приёма (% - %, день недели %) не попадает в активную смену врача id=%',
            v_local_start::time, v_local_end::time, v_day_of_week, NEW.employee_id
            USING ERRCODE = 'P0001';
END IF;

RETURN NEW;
END;
$$;

CREATE TRIGGER trg_check_appointment_within_schedule
    BEFORE INSERT OR UPDATE ON appointments
    FOR EACH ROW
    EXECUTE FUNCTION check_appointment_within_schedule();