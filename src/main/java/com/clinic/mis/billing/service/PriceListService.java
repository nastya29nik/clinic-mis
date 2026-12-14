package com.clinic.mis.billing.service;

import com.clinic.mis.billing.dto.ClinicServiceRequest;
import com.clinic.mis.billing.dto.ClinicServiceResponse;
import com.clinic.mis.billing.entity.ClinicService;
import com.clinic.mis.billing.repository.ClinicServiceRepository;
import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceListService {

    private final ClinicServiceRepository clinicServiceRepository;

    public PriceListService(ClinicServiceRepository clinicServiceRepository) {
        this.clinicServiceRepository = clinicServiceRepository;
    }

    @Transactional(readOnly = true)
    public Page<ClinicServiceResponse> findAll(String category, Boolean active, Pageable pageable) {
        Specification<ClinicService> spec = (root, query, cb) -> cb.conjunction();
        if (category != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), category.trim()));
        }
        if (active != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("isActive"), active));
        }
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return clinicServiceRepository.findAll(spec, stable).map(ClinicServiceResponse::from);
    }

    @Transactional(readOnly = true)
    public ClinicServiceResponse findById(Long id) {
        return ClinicServiceResponse.from(findEntityById(id));
    }

    @Transactional
    public ClinicServiceResponse create(ClinicServiceRequest request) {
        ClinicService clinicService = new ClinicService();
        applyRequest(clinicService, request);
        return ClinicServiceResponse.from(clinicServiceRepository.save(clinicService));
    }

    @Transactional
    public ClinicServiceResponse update(Long id, ClinicServiceRequest request) {
        ClinicService clinicService = findEntityById(id);
        applyRequest(clinicService, request);
        return ClinicServiceResponse.from(clinicServiceRepository.save(clinicService));
    }

    @Transactional
    public void delete(Long id) {
        clinicServiceRepository.delete(findEntityById(id));
        clinicServiceRepository.flush();
    }

    private ClinicService findEntityById(Long id) {
        return clinicServiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Услуга с id=" + id + " не найдена"));
    }

    private void applyRequest(ClinicService clinicService, ClinicServiceRequest request) {
        clinicService.setName(request.name().trim());
        clinicService.setCategory(request.category().trim());
        clinicService.setBasePrice(request.basePrice());
        clinicService.setDescription(request.description());
        if (request.isActive() != null) {
            clinicService.setIsActive(request.isActive());
        }
    }
}
