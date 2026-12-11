package com.clinic.mis.emr.service;

import com.clinic.mis.emr.dto.PatientRequestDto;
import com.clinic.mis.emr.dto.PatientResponseDto;
import com.clinic.mis.emr.model.Patient;
import com.clinic.mis.emr.repository.PatientRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class PatientService {

    private final PatientRepository patientRepository;

    public PatientService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public Page<PatientResponseDto> getAllPatients(Pageable pageable) {
        return patientRepository.findAll(pageable)
                .map(PatientResponseDto::fromEntity);
    }

    public PatientResponseDto getPatientById(Long id) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пациент с ID " + id + " не найден"));
        return PatientResponseDto.fromEntity(patient);
    }

    @Transactional
    public PatientResponseDto createPatient(PatientRequestDto dto) {
        if (patientRepository.existsByPhone(dto.phone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Пациент с телефоном " + dto.phone() + " уже зарегистрирован");
        }
        if (dto.snils() != null && !dto.snils().isBlank() && patientRepository.existsBySnils(dto.snils())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Пациент с таким СНИЛС уже зарегистрирован");
        }

        Patient patient = new Patient(
                dto.fullName(),
                dto.birthDate(),
                dto.phone(),
                dto.insurancePolicy(),
                dto.snils()
        );

        Patient saved = patientRepository.save(patient);
        return PatientResponseDto.fromEntity(saved);
    }

    @Transactional
    public PatientResponseDto updatePatient(Long id, PatientRequestDto dto) {
        Patient patient = patientRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Пациент с ID " + id + " не найден"));

        patient.setFullName(dto.fullName());
        patient.setBirthDate(dto.birthDate());
        patient.setPhone(dto.phone());
        patient.setInsurancePolicy(dto.insurancePolicy());
        patient.setSnils(dto.snils());

        Patient updated = patientRepository.save(patient);
        return PatientResponseDto.fromEntity(updated);
    }

    @Transactional
    public void deletePatient(Long id) {
        if (!patientRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Пациент с ID " + id + " не найден");
        }
        patientRepository.deleteById(id);
    }
}