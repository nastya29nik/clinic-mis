package com.clinic.mis.billing.service;

import com.clinic.mis.billing.dto.CumulativeRevenueResponse;
import com.clinic.mis.billing.dto.InvoiceDetailsResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueRankResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueResponse;
import com.clinic.mis.billing.dto.SpecializationRevenueResponse;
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

    @Transactional(readOnly = true)
    public List<CumulativeRevenueResponse> findCumulativeMonthlyRevenue() {
        return jdbcTemplate.query("""
                SELECT revenue_month, paid_invoice_count, total_revenue,
                       SUM(total_revenue) OVER (
                           ORDER BY revenue_month ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                       ) AS cumulative_revenue
                FROM mv_monthly_revenue
                ORDER BY revenue_month
                """, (rs, rowNum) -> new CumulativeRevenueResponse(
                rs.getObject("revenue_month", LocalDate.class),
                rs.getLong("paid_invoice_count"),
                rs.getBigDecimal("total_revenue"),
                rs.getBigDecimal("cumulative_revenue")
        ));
    }

    @Transactional(readOnly = true)
    public List<MonthlyRevenueRankResponse> findMonthlyRevenueRanking() {
        return jdbcTemplate.query("""
                SELECT revenue_month, paid_invoice_count, total_revenue,
                       DENSE_RANK() OVER (ORDER BY total_revenue DESC) AS revenue_rank
                FROM mv_monthly_revenue
                ORDER BY revenue_rank, revenue_month
                """, (rs, rowNum) -> new MonthlyRevenueRankResponse(
                rs.getObject("revenue_month", LocalDate.class),
                rs.getLong("paid_invoice_count"),
                rs.getBigDecimal("total_revenue"),
                rs.getLong("revenue_rank")
        ));
    }

    @Transactional(readOnly = true)
    public List<SpecializationRevenueResponse> findSpecializationRevenue(LocalDate dateFrom, LocalDate dateTo, int top) {
        if (dateTo.isBefore(dateFrom)) {
            throw new IllegalArgumentException("Дата окончания не может быть раньше даты начала");
        }
        if (top < 1) {
            throw new IllegalArgumentException("Количество услуг в топе должно быть положительным");
        }

        return jdbcTemplate.query("""
                WITH paid_invoices AS (
                    SELECT inv.id AS invoice_id, employee.specialization_id, inv.total_amount
                    FROM invoices inv
                    JOIN appointments appointment ON appointment.id = inv.appointment_id
                    JOIN employees employee ON employee.id = appointment.employee_id
                    WHERE inv.status = 'PAID'
                      AND inv.paid_at >= (CAST(? AS timestamp) AT TIME ZONE 'Europe/Moscow')
                      AND inv.paid_at < ((CAST(? AS timestamp) + INTERVAL '1 day') AT TIME ZONE 'Europe/Moscow')
                ), invoice_totals AS (
                    SELECT specialization_id, COUNT(*) AS paid_invoice_count,
                           ROUND(AVG(total_amount), 2) AS average_check
                    FROM paid_invoices
                    GROUP BY specialization_id
                ), service_totals AS (
                    SELECT paid.specialization_id, item.service_id,
                           SUM(item.quantity) AS service_quantity,
                           SUM(item.price_at_moment * item.quantity) AS service_revenue
                    FROM paid_invoices paid
                    JOIN invoice_items item ON item.invoice_id = paid.invoice_id
                    GROUP BY paid.specialization_id, item.service_id
                    HAVING SUM(item.price_at_moment * item.quantity) > 0
                ), ranked_services AS (
                    SELECT specialization_id, service_id, service_quantity, service_revenue,
                           ROW_NUMBER() OVER (
                               PARTITION BY specialization_id ORDER BY service_revenue DESC, service_id
                           ) AS service_rank
                    FROM service_totals
                ), report_specializations AS (
                    SELECT id AS specialization_id, name AS specialization_name
                    FROM specializations
                    UNION ALL
                    SELECT NULL, 'Без специализации'
                    WHERE EXISTS (SELECT 1 FROM invoice_totals WHERE specialization_id IS NULL)
                )
                SELECT spec.specialization_id, spec.specialization_name,
                       COALESCE(totals.paid_invoice_count, 0) AS paid_invoice_count, totals.average_check,
                       ranked.service_rank, ranked.service_id, service.name AS service_name,
                       ranked.service_quantity, ranked.service_revenue
                FROM report_specializations spec
                LEFT JOIN invoice_totals totals ON totals.specialization_id IS NOT DISTINCT FROM spec.specialization_id
                LEFT JOIN ranked_services ranked ON ranked.specialization_id IS NOT DISTINCT FROM spec.specialization_id
                                                AND ranked.service_rank <= ?
                LEFT JOIN services service ON service.id = ranked.service_id
                ORDER BY spec.specialization_id NULLS LAST, ranked.service_rank
                """, (rs, rowNum) -> new SpecializationRevenueResponse(
                rs.getObject("specialization_id", Long.class),
                rs.getString("specialization_name"),
                rs.getLong("paid_invoice_count"),
                rs.getBigDecimal("average_check"),
                rs.getObject("service_rank", Long.class),
                rs.getObject("service_id", Long.class),
                rs.getString("service_name"),
                rs.getObject("service_quantity", Long.class),
                rs.getBigDecimal("service_revenue")
        ), dateFrom, dateTo, top);
    }

    @Transactional
    public void refreshMonthlyRevenue() {
        jdbcTemplate.execute("SELECT refresh_monthly_revenue_mv()");
    }
}
