CREATE INDEX idx_appointments_start_at
    ON appointments (start_at);

CREATE INDEX idx_appointments_patient_start_at
    ON appointments (patient_id, start_at);

CREATE INDEX idx_invoices_unpaid_created_at
    ON invoices (created_at DESC, id DESC)
    WHERE status = 'UNPAID';

CREATE INDEX idx_invoices_paid_at
    ON invoices (paid_at)
    WHERE status = 'PAID';

CREATE INDEX idx_invoice_items_invoice_id
    ON invoice_items (invoice_id);
