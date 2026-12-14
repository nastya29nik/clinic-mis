CREATE VIEW v_unpaid_invoices AS
SELECT inv.id            AS invoice_id,
       inv.appointment_id,
       patient.id        AS patient_id,
       patient.full_name AS patient_name,
       patient.phone     AS patient_phone,
       inv.total_amount,
       inv.created_at
FROM invoices inv
         JOIN appointments appointment ON appointment.id = inv.appointment_id
         JOIN patients patient ON patient.id = appointment.patient_id
WHERE inv.status = 'UNPAID';

CREATE VIEW v_invoice_details AS
SELECT inv.id       AS invoice_id,
       inv.appointment_id,
       inv.status,
       inv.total_amount,
       inv.payment_method,
       inv.created_at,
       inv.paid_at,
       item.id      AS invoice_item_id,
       item.service_id,
       service.name AS service_name,
       item.price_at_moment,
       item.quantity,
       item.price_at_moment * item.quantity AS line_total
FROM invoices inv
         LEFT JOIN invoice_items item ON item.invoice_id = inv.id
         LEFT JOIN services service ON service.id = item.service_id;

CREATE MATERIALIZED VIEW mv_monthly_revenue AS
SELECT date_trunc('month', paid_at AT TIME ZONE 'Europe/Moscow')::date AS revenue_month,
       COUNT(*) AS paid_invoice_count,
       SUM(total_amount) AS total_revenue
FROM invoices
WHERE status = 'PAID'
GROUP BY revenue_month;

CREATE UNIQUE INDEX idx_mv_monthly_revenue_month
    ON mv_monthly_revenue (revenue_month);

CREATE OR REPLACE FUNCTION refresh_monthly_revenue_mv()
RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, pg_temp
AS $$
BEGIN
    REFRESH MATERIALIZED VIEW CONCURRENTLY public.mv_monthly_revenue;
END;
$$;

REVOKE ALL ON FUNCTION refresh_monthly_revenue_mv() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION refresh_monthly_revenue_mv() TO clinic_app_user;

REVOKE INSERT, UPDATE, DELETE ON v_unpaid_invoices, v_invoice_details, mv_monthly_revenue FROM clinic_app_user;
GRANT SELECT ON v_unpaid_invoices, v_invoice_details, mv_monthly_revenue TO clinic_app_user;
