package com.clinic.mis.emr.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.emr.dto.PatientRequestDto;
import com.clinic.mis.emr.dto.PatientResponseDto;
import com.clinic.mis.emr.model.Patient;
import com.clinic.mis.emr.repository.PatientRepository;
import com.clinic.mis.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PatientService {

    private final PatientRepository patientRepository;

    public PatientService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public Page<PatientResponseDto> getAllPatients(Pageable pageable) {
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return patientRepository.findAll(stable)
                .map(PatientResponseDto::fromEntity);
    }

    public PatientResponseDto getPatientById(Long id) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пациент с id=" + id + " не найден"));
        return PatientResponseDto.fromEntity(patient);
    }

    @Transactional
    public PatientResponseDto createPatient(PatientRequestDto dto) {
        String phone = dto.phone().trim();
        String snils = (dto.snils() != null && !dto.snils().isBlank()) ? dto.snils().trim() : null;
        String policy = (dto.insurancePolicy() != null && !dto.insurancePolicy().isBlank()) ? dto.insurancePolicy().trim() : null;

        if (patientRepository.existsByPhone(phone)) {
            throw new IllegalStateException("Пациент с телефоном " + phone + " уже зарегистрирован");
        }
        if (snils != null && patientRepository.existsBySnils(snils)) {
            throw new IllegalStateException("Пациент с таким СНИЛС уже зарегистрирован");
        }

        Patient patient = new Patient(
                dto.fullName().trim(),
                dto.birthDate(),
                phone,
                policy,
                snils
        );

        Patient saved = patientRepository.save(patient);
        return PatientResponseDto.fromEntity(saved);
    }

    @Transactional
    public PatientResponseDto updatePatient(Long id, PatientRequestDto dto) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Пациент с id=" + id + " не найден"));

        String snils = (dto.snils() != null && !dto.snils().isBlank()) ? dto.snils().trim() : null;
        String policy = (dto.insurancePolicy() != null && !dto.insurancePolicy().isBlank()) ? dto.insurancePolicy().trim() : null;

        patient.setFullName(dto.fullName().trim());
        patient.setBirthDate(dto.birthDate());
        patient.setPhone(dto.phone().trim());
        patient.setInsurancePolicy(policy);
        patient.setSnils(snils);

        Patient updated = patientRepository.save(patient);
        return PatientResponseDto.fromEntity(updated);
    }

    @Transactional
    public void deletePatient(Long id) {
        if (!patientRepository.existsById(id)) {
            throw new ResourceNotFoundException("Пациент с id=" + id + " не найден");
        }
        patientRepository.deleteById(id);
    }
}