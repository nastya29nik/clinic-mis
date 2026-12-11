package com.clinic.mis.scheduling.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.dto.SpecializationRequest;
import com.clinic.mis.scheduling.dto.SpecializationResponse;
import com.clinic.mis.scheduling.entity.Specialization;
import com.clinic.mis.scheduling.repository.SpecializationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SpecializationService {

    private final SpecializationRepository specializationRepository;

    public SpecializationService(SpecializationRepository specializationRepository) {
        this.specializationRepository = specializationRepository;
    }

    @Transactional(readOnly = true)
    public Page<SpecializationResponse> findAll(Pageable pageable) {
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return specializationRepository.findAll(stable).map(SpecializationResponse::from);
    }

    @Transactional(readOnly = true)
    public SpecializationResponse findById(Long id) {
        Specialization entity = specializationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Специализация с id=" + id + " не найдена"));
        return SpecializationResponse.from(entity);
    }

    @Transactional
    public SpecializationResponse create(SpecializationRequest request) {
        Specialization entity = new Specialization();
        entity.setName(request.name().trim());
        entity.setDescription(request.description());
        return SpecializationResponse.from(specializationRepository.save(entity));
    }

    @Transactional
    public SpecializationResponse update(Long id, SpecializationRequest request) {
        Specialization entity = specializationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Специализация с id=" + id + " не найдена"));
        entity.setName(request.name().trim());
        entity.setDescription(request.description());
        return SpecializationResponse.from(specializationRepository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        if (!specializationRepository.existsById(id)) {
            throw new ResourceNotFoundException("Специализация с id=" + id + " не найдена");
        }
        specializationRepository.deleteById(id);
        specializationRepository.flush();
    }
}
