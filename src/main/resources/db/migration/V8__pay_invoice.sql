CREATE OR REPLACE PROCEDURE pay_invoice(
    p_invoice_id     BIGINT,
    p_payment_method TEXT
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_invoice_status VARCHAR(20);
BEGIN
    IF p_payment_method IS NULL OR p_payment_method NOT IN ('CASH', 'CARD', 'ONLINE') THEN
        RAISE EXCEPTION 'Способ оплаты должен быть CASH, CARD или ONLINE'
            USING ERRCODE = 'P0001';
    END IF;

    SELECT status
    INTO v_invoice_status
    FROM invoices
    WHERE id = p_invoice_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Счёт с id=% не найден', p_invoice_id
            USING ERRCODE = 'P0001';
    END IF;

    IF v_invoice_status <> 'UNPAID' THEN
        RAISE EXCEPTION 'Нельзя оплатить счёт с id=% в статусе %', p_invoice_id, v_invoice_status
            USING ERRCODE = 'P0001';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM invoice_items WHERE invoice_id = p_invoice_id) THEN
        RAISE EXCEPTION 'Нельзя оплатить счёт с id=% без позиций', p_invoice_id
            USING ERRCODE = 'P0001';
    END IF;

    UPDATE invoices
    SET status = 'PAID',
        payment_method = p_payment_method,
        paid_at = NOW()
    WHERE id = p_invoice_id;
END;
$$;

REVOKE EXECUTE ON PROCEDURE pay_invoice(BIGINT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON PROCEDURE pay_invoice(BIGINT, TEXT) TO clinic_app_user;
