package com.clinic.mis.billing;

import com.clinic.mis.TestcontainersConfiguration;
import com.clinic.mis.billing.dto.CumulativeRevenueResponse;
import com.clinic.mis.billing.dto.InvoiceDetailsResponse;
import com.clinic.mis.billing.dto.MonthlyRevenueRankResponse;
import com.clinic.mis.billing.dto.SpecializationRevenueResponse;
import com.clinic.mis.billing.entity.InvoiceStatus;
import com.clinic.mis.billing.entity.PaymentMethod;
import com.clinic.mis.billing.service.BillingReportService;
import com.clinic.mis.billing.service.BillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class BillingIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BillingService billingService;

    @Autowired
    private BillingReportService billingReportService;

    private long patientId;

    @BeforeEach
    void createPatient() {
        patientId = jdbcTemplate.queryForObject("""
                INSERT INTO patients (full_name, birth_date, phone)
                VALUES ('Тестовый пациент биллинга', DATE '1990-01-01', '+79990009900')
                RETURNING id
                """, Long.class);
    }

    @Test
    void shouldReturnExpectedResultsForThreeAnalyticalQueries() {
        // Rollback restores the seed invoices and the materialized view after the test.
        jdbcTemplate.update("""
                UPDATE invoices SET status = 'UNPAID', paid_at = NULL, payment_method = NULL
                WHERE status = 'PAID'
                """);
        long consultation = createService("Тестовая консультация");
        long procedure = createService("Тестовая процедура");

        long first = createInvoice(0);
        addItem(first, consultation, "10.00", 3);
        addItem(first, procedure, "80.00", 1);
        markPaidAt(first, "2090-01-03T10:00:00Z");
        addPaidInvoice(1, consultation, "45.00", 2, "2090-01-18T10:00:00Z");
        addPaidInvoice(2, consultation, "100.00", 1, "2090-02-18T10:00:00Z");
        addPaidInvoice(3, consultation, "200.00", 1, "2090-04-18T10:00:00Z");
        billingReportService.refreshMonthlyRevenue();

        LocalDate january = LocalDate.of(2090, 1, 1);
        LocalDate february = LocalDate.of(2090, 2, 1);
        LocalDate april = LocalDate.of(2090, 4, 1);
        long therapy = jdbcTemplate.queryForObject(
                "SELECT specialization_id FROM employees WHERE login = 'doctor_ivanov'", Long.class);

        assertThat(billingReportService.findSpecializationRevenue(january, february.minusDays(1), 2))
                .filteredOn(row -> row.specializationId().equals(therapy))
                .containsExactly(
                        new SpecializationRevenueResponse(therapy, "Терапия", 2, new BigDecimal("100.00"),
                                1L, consultation, "Тестовая консультация", 5L, new BigDecimal("120.00")),
                        new SpecializationRevenueResponse(therapy, "Терапия", 2, new BigDecimal("100.00"),
                                2L, procedure, "Тестовая процедура", 1L, new BigDecimal("80.00"))
                );

        assertThat(billingReportService.findCumulativeMonthlyRevenue()).containsExactly(
                new CumulativeRevenueResponse(january, 2, new BigDecimal("200.00"), new BigDecimal("200.00")),
                new CumulativeRevenueResponse(february, 1, new BigDecimal("100.00"), new BigDecimal("300.00")),
                new CumulativeRevenueResponse(april, 1, new BigDecimal("200.00"), new BigDecimal("500.00"))
        );

        assertThat(billingReportService.findMonthlyRevenueRanking()).containsExactly(
                new MonthlyRevenueRankResponse(january, 2, new BigDecimal("200.00"), 1),
                new MonthlyRevenueRankResponse(april, 1, new BigDecimal("200.00"), 1),
                new MonthlyRevenueRankResponse(february, 1, new BigDecimal("100.00"), 2)
        );
    }

    @Test
    void shouldRejectSecondPaymentAndChangesToClosedInvoiceItems() {
        long serviceId = createService("Тестовая позиция закрытого счёта");
        long invoiceId = createInvoice(0);
        addItem(invoiceId, serviceId, "120.50", 2);

        billingService.payInvoice(invoiceId, PaymentMethod.CARD);

        InvoiceDetailsResponse paid = billingReportService.findInvoiceDetails(invoiceId);
        assertThat(paid.status()).isEqualTo(InvoiceStatus.PAID);
        assertThat(paid.paymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(paid.paidAt()).isNotNull();

        assertDatabaseRejection(() -> billingService.payInvoice(invoiceId, PaymentMethod.CASH),
                "Нельзя оплатить счёт с id=%d в статусе PAID".formatted(invoiceId));

        assertThat(billingReportService.findInvoiceDetails(invoiceId)).isEqualTo(paid);
        assertClosedInvoiceItemsCannotBeChanged(paid);

        long cancelledId = createInvoice(1);
        addItem(cancelledId, serviceId, "120.50", 2);
        jdbcTemplate.update("UPDATE invoices SET status = 'CANCELLED' WHERE id = ?", cancelledId);
        InvoiceDetailsResponse cancelled = billingReportService.findInvoiceDetails(cancelledId);
        assertThat(cancelled.status()).isEqualTo(InvoiceStatus.CANCELLED);
        assertClosedInvoiceItemsCannotBeChanged(cancelled);
    }

    private void assertClosedInvoiceItemsCannotBeChanged(InvoiceDetailsResponse closed) {
        assertThat(closed.items()).hasSize(1);
        long invoiceId = closed.invoiceId();
        long itemId = closed.items().getFirst().invoiceItemId();

        String expectedMessage = "Нельзя изменить позиции счёта с id=%d в статусе %s"
                .formatted(invoiceId, closed.status());
        assertDatabaseRejection(() -> jdbcTemplate.update(
                "UPDATE invoice_items SET quantity = 3 WHERE id = ?", itemId), expectedMessage);

        assertThat(billingReportService.findInvoiceDetails(invoiceId)).isEqualTo(closed);
    }

    private long createService(String name) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO services (name, category, base_price)
                VALUES (?, 'Тестирование', 500.00)
                RETURNING id
                """, Long.class, name);
    }

    private long createInvoice(int slot) {
        OffsetDateTime startAt = OffsetDateTime.parse("2089-12-20T09:00:00+03:00").plusMinutes(30L * slot);
        OffsetDateTime endAt = startAt.plusMinutes(30);
        long appointmentId = jdbcTemplate.queryForObject("""
                INSERT INTO appointments (patient_id, employee_id, start_at, end_at, status)
                SELECT ?, id, ?, ?, 'COMPLETED' FROM employees WHERE login = 'doctor_ivanov'
                RETURNING id
                """, Long.class, patientId, startAt, endAt);
        return jdbcTemplate.queryForObject("""
                INSERT INTO invoices (appointment_id, created_at) VALUES (?, ?) RETURNING id
                """, Long.class, appointmentId, endAt);
    }

    private void addItem(long invoiceId, long serviceId, String price, int quantity) {
        jdbcTemplate.update("""
                INSERT INTO invoice_items (invoice_id, service_id, price_at_moment, quantity)
                VALUES (?, ?, ?, ?)
                """, invoiceId, serviceId, new BigDecimal(price), quantity);
    }

    private void addPaidInvoice(int slot, long serviceId, String price, int quantity, String paidAt) {
        long invoiceId = createInvoice(slot);
        addItem(invoiceId, serviceId, price, quantity);
        markPaidAt(invoiceId, paidAt);
    }

    private void markPaidAt(long invoiceId, String paidAt) {
        jdbcTemplate.update("""
                UPDATE invoices SET status = 'PAID', paid_at = ?, payment_method = 'CARD' WHERE id = ?
                """, OffsetDateTime.parse(paidAt), invoiceId);
    }

    private void assertDatabaseRejection(Runnable action, String expectedMessage) {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            // A rejected PostgreSQL statement aborts the transaction until rollback to a savepoint.
            Savepoint savepoint = connection.setSavepoint();
            try {
                assertThatThrownBy(action::run).rootCause().isInstanceOfSatisfying(SQLException.class, error -> {
                    assertThat(error.getSQLState()).isEqualTo("P0001");
                    assertThat(error.getMessage()).contains(expectedMessage);
                });
            } finally {
                connection.rollback(savepoint);
                connection.releaseSavepoint(savepoint);
            }
            return null;
        });
    }
}
