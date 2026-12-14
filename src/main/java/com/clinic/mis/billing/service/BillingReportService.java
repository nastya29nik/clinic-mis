package com.clinic.mis.billing.service;

import com.clinic.mis.billing.dto.InvoiceDetailsResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueResponse;
import com.clinic.mis.billing.dto.UnpaidInvoiceResponse;
import com.clinic.mis.billing.entity.InvoiceStatus;
import com.clinic.mis.billing.entity.PaymentMethod;
import com.clinic.mis.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class BillingReportService {

    private final JdbcTemplate jdbcTemplate;

    public BillingReportService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public List<UnpaidInvoiceResponse> findUnpaidInvoices() {
        return jdbcTemplate.query("""
                SELECT invoice_id, appointment_id, patient_id, patient_name, patient_phone, total_amount, created_at
                FROM v_unpaid_invoices
                ORDER BY created_at DESC, invoice_id DESC
                """, (rs, rowNum) -> new UnpaidInvoiceResponse(
                rs.getLong("invoice_id"),
                rs.getLong("appointment_id"),
                rs.getLong("patient_id"),
                rs.getString("patient_name"),
                rs.getString("patient_phone"),
                rs.getBigDecimal("total_amount"),
                rs.getObject("created_at", OffsetDateTime.class)
        ));
    }

    @Transactional(readOnly = true)
    public InvoiceDetailsResponse findInvoiceDetails(Long invoiceId) {
        return jdbcTemplate.query("""
                SELECT invoice_id, appointment_id, status, total_amount, payment_method, created_at, paid_at,
                       invoice_item_id, service_id, service_name, price_at_moment, quantity, line_total
                FROM v_invoice_details
                WHERE invoice_id = ?
                ORDER BY invoice_item_id
                """, rs -> {
            if (!rs.next()) {
                throw new ResourceNotFoundException("Счёт с id=" + invoiceId + " не найден");
            }

            long appointmentId = rs.getLong("appointment_id");
            InvoiceStatus status = InvoiceStatus.valueOf(rs.getString("status"));
            BigDecimal totalAmount = rs.getBigDecimal("total_amount");
            String method = rs.getString("payment_method");
            PaymentMethod paymentMethod = method == null ? null : PaymentMethod.valueOf(method);
            OffsetDateTime createdAt = rs.getObject("created_at", OffsetDateTime.class);
            OffsetDateTime paidAt = rs.getObject("paid_at", OffsetDateTime.class);
            List<InvoiceDetailsResponse.Item> items = new ArrayList<>();

            do {
                Long itemId = rs.getObject("invoice_item_id", Long.class);
                if (itemId != null) {
                    items.add(new InvoiceDetailsResponse.Item(
                            itemId,
                            rs.getLong("service_id"),
                            rs.getString("service_name"),
                            rs.getBigDecimal("price_at_moment"),
                            rs.getInt("quantity"),
                            rs.getBigDecimal("line_total")
                    ));
                }
            } while (rs.next());

            return new InvoiceDetailsResponse(invoiceId, appointmentId, status, totalAmount,
                    paymentMethod, createdAt, paidAt, List.copyOf(items));
        }, invoiceId);
    }

    @Transactional(readOnly = true)
    public List<MonthlyRevenueResponse> findMonthlyRevenue() {
        return jdbcTemplate.query("""
                SELECT revenue_month, paid_invoice_count, total_revenue
                FROM mv_monthly_revenue
                ORDER BY revenue_month
                """, (rs, rowNum) -> new MonthlyRevenueResponse(
                rs.getObject("revenue_month", LocalDate.class),
                rs.getLong("paid_invoice_count"),
                rs.getBigDecimal("total_revenue")
        ));
    }

    @Transactional
    public void refreshMonthlyRevenue() {
        jdbcTemplate.execute("SELECT refresh_monthly_revenue_mv()");
    }
}
