package com.clinic.mis.emr.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.emr.dto.AuditLogResponseDto;
import com.clinic.mis.emr.model.AuditLog;
import com.clinic.mis.emr.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
@Transactional(readOnly = true)
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public Page<AuditLogResponseDto> findLogs(
            String tableName,
            Long recordId,
            String operation,
            OffsetDateTime from,
            OffsetDateTime to,
            Pageable pageable) {

        Specification<AuditLog> spec = (root, query, cb) -> cb.conjunction();

        if (tableName != null && !tableName.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("tableName"), tableName.trim()));
        }
        if (recordId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("recordId"), recordId));
        }
        if (operation != null && !operation.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("operation"), operation.trim().toUpperCase()));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("changedAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("changedAt"), to));
        }

        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return auditLogRepository.findAll(spec, stable)
                .map(AuditLogResponseDto::fromEntity);
    }
}