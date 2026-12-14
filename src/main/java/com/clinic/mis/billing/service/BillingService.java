package com.clinic.mis.billing.service;

import com.clinic.mis.billing.dto.InvoiceItemRequest;
import com.clinic.mis.billing.entity.ClinicService;
import com.clinic.mis.billing.entity.Invoice;
import com.clinic.mis.billing.entity.InvoiceItem;
import com.clinic.mis.billing.entity.PaymentMethod;
import com.clinic.mis.billing.repository.ClinicServiceRepository;
import com.clinic.mis.billing.repository.InvoiceItemRepository;
import com.clinic.mis.billing.repository.InvoiceRepository;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.entity.AppointmentStatus;
import com.clinic.mis.scheduling.repository.AppointmentRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BillingService {

    private final AppointmentRepository appointmentRepository;
    private final ClinicServiceRepository clinicServiceRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final JdbcTemplate jdbcTemplate;

    public BillingService(AppointmentRepository appointmentRepository,
                          ClinicServiceRepository clinicServiceRepository,
                          InvoiceRepository invoiceRepository,
                          InvoiceItemRepository invoiceItemRepository,
                          JdbcTemplate jdbcTemplate) {
        this.appointmentRepository = appointmentRepository;
        this.clinicServiceRepository = clinicServiceRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public Long createInvoiceForAppointment(Long appointmentId, List<InvoiceItemRequest> items) {
        if (appointmentId == null || appointmentId <= 0) {
            throw new IllegalArgumentException("ID приёма должен быть положительным");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Счёт должен содержать хотя бы одну позицию");
        }
        for (InvoiceItemRequest item : items) {
            if (item == null || item.serviceId() == null || item.serviceId() <= 0
                    || item.quantity() == null || item.quantity() <= 0) {
                throw new IllegalArgumentException("В каждой позиции требуются корректный ID услуги и положительное количество");
            }
        }

        // Read the database status because a trigger can change it during the EMR transaction.
        AppointmentStatus status = jdbcTemplate.query("SELECT status FROM appointments WHERE id = ? FOR UPDATE",
                        (rs, rowNum) -> AppointmentStatus.valueOf(rs.getString("status")), appointmentId)
                .stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Приём с id=" + appointmentId + " не найден"));
        if (status == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException("Нельзя выставить счёт на отменённый приём");
        }
        if (invoiceRepository.existsByAppointmentId(appointmentId)) {
            throw new IllegalStateException("Счёт для приёма с id=" + appointmentId + " уже существует");
        }

        List<Long> serviceIds = items.stream().map(InvoiceItemRequest::serviceId).distinct().toList();
        Map<Long, ClinicService> services = clinicServiceRepository.findAllById(serviceIds).stream()
                .collect(Collectors.toMap(ClinicService::getId, Function.identity()));
        for (Long serviceId : serviceIds) {
            if (!services.containsKey(serviceId)) {
                throw new ResourceNotFoundException("Услуга с id=" + serviceId + " не найдена");
            }
        }

        Invoice invoice = new Invoice();
        invoice.setAppointment(appointmentRepository.getReferenceById(appointmentId));
        Invoice saved = invoiceRepository.save(invoice);
        List<InvoiceItem> positions = items.stream().map(item -> {
            ClinicService service = services.get(item.serviceId());
            InvoiceItem position = new InvoiceItem();
            position.setInvoice(saved);
            position.setService(service);
            position.setPriceAtMoment(service.getBasePrice());
            position.setQuantity(item.quantity());
            return position;
        }).toList();
        invoiceItemRepository.saveAllAndFlush(positions);
        return saved.getId();
    }

    @Transactional
    public void payInvoice(Long invoiceId, PaymentMethod paymentMethod) {
        jdbcTemplate.update("CALL pay_invoice(?, ?)", invoiceId, paymentMethod.name());
    }
}
