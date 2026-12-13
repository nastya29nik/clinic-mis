DROP TRIGGER IF EXISTS trg_audit_appointments ON appointments;

CREATE TRIGGER trg_audit_appointments_ins_del
    AFTER INSERT OR DELETE ON appointments
    FOR EACH ROW
    EXECUTE FUNCTION fn_audit_log_trigger();

CREATE TRIGGER trg_audit_appointments_upd
    AFTER UPDATE ON appointments
    FOR EACH ROW
    WHEN (OLD IS DISTINCT FROM NEW)
    EXECUTE FUNCTION fn_audit_log_trigger();

DROP TRIGGER IF EXISTS trg_audit_medical_records ON medical_records;

CREATE TRIGGER trg_audit_medical_records_ins_del
    AFTER INSERT OR DELETE ON medical_records
    FOR EACH ROW
    EXECUTE FUNCTION fn_audit_log_trigger();

CREATE TRIGGER trg_audit_medical_records_upd
    AFTER UPDATE ON medical_records
    FOR EACH ROW
    WHEN (OLD IS DISTINCT FROM NEW)
    EXECUTE FUNCTION fn_audit_log_trigger();


ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS cancel_reason TEXT;

CREATE OR REPLACE PROCEDURE cancel_appointment(
    p_appointment_id BIGINT,
    p_reason         TEXT DEFAULT NULL
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
v_appointment_status VARCHAR(20);
    v_invoice_id         BIGINT;
    v_invoice_status     VARCHAR(20);
BEGIN
SELECT status INTO v_appointment_status
FROM appointments
WHERE id = p_appointment_id
    FOR UPDATE;

IF NOT FOUND THEN
        RAISE EXCEPTION 'Приём с id=% не найден', p_appointment_id
            USING ERRCODE = 'P0001';
END IF;

    IF v_appointment_status = 'COMPLETED' THEN
        RAISE EXCEPTION 'Нельзя отменить уже завершённый приём (id=%)', p_appointment_id
            USING ERRCODE = 'P0001';
END IF;

    IF v_appointment_status = 'CANCELLED' THEN
        RAISE EXCEPTION 'Приём с id=% уже был отменён ранее', p_appointment_id
            USING ERRCODE = 'P0001';
END IF;

SELECT id, status INTO v_invoice_id, v_invoice_status
FROM invoices
WHERE appointment_id = p_appointment_id
    FOR UPDATE;

IF FOUND THEN
        IF v_invoice_status = 'PAID' THEN
            RAISE EXCEPTION 'Нельзя отменить приём (id=%): счёт (id=%) уже оплачен',
                p_appointment_id, v_invoice_id
                USING ERRCODE = 'P0001';
        ELSIF v_invoice_status = 'UNPAID' THEN
UPDATE invoices
SET status = 'CANCELLED'
WHERE id = v_invoice_id;
END IF;
END IF;

UPDATE appointments
SET status = 'CANCELLED',
    cancel_reason = NULLIF(btrim(p_reason), '')
WHERE id = p_appointment_id;
END;
$$;

GRANT EXECUTE ON PROCEDURE cancel_appointment(BIGINT, TEXT) TO clinic_app_user;