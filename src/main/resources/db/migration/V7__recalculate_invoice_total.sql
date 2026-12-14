CREATE OR REPLACE FUNCTION fn_recalculate_invoice_total()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    v_invoice_ids BIGINT[];
    v_invoice RECORD;
BEGIN
    v_invoice_ids := CASE TG_OP
        WHEN 'INSERT' THEN ARRAY[NEW.invoice_id]
        WHEN 'DELETE' THEN ARRAY[OLD.invoice_id]
        ELSE ARRAY[OLD.invoice_id, NEW.invoice_id]
    END;

    FOR v_invoice IN
        SELECT id, status
        FROM invoices
        WHERE id = ANY (v_invoice_ids)
        ORDER BY id
        FOR NO KEY UPDATE
    LOOP
        IF v_invoice.status IN ('PAID', 'CANCELLED') THEN
            RAISE EXCEPTION 'Нельзя изменить позиции счёта с id=% в статусе %', v_invoice.id, v_invoice.status
                USING ERRCODE = 'P0001';
        END IF;
    END LOOP;

    UPDATE invoices AS inv
    SET total_amount = (
        SELECT COALESCE(SUM(item.price_at_moment * item.quantity), 0)
        FROM invoice_items AS item
        WHERE item.invoice_id = inv.id
    )
    WHERE inv.id = ANY (v_invoice_ids);

    RETURN NULL;
END;
$$;

CREATE TRIGGER trg_recalculate_invoice_total
    AFTER INSERT OR UPDATE OR DELETE ON invoice_items
    FOR EACH ROW
    EXECUTE FUNCTION fn_recalculate_invoice_total();
