package com.clinic.mis.emr.dto;

import com.clinic.mis.emr.model.AuditLog;

import java.time.OffsetDateTime;
import java.util.Map;

public record AuditLogResponseDto(
        Long id,
        String tableName,
        Long recordId,
        String operation,
        String changedBy,
        OffsetDateTime changedAt,
        Map<String, Object> oldData,
        Map<String, Object> newData
) {
    public static AuditLogResponseDto fromEntity(AuditLog log) {
        return new AuditLogResponseDto(
                log.getId(),
                log.getTableName(),
                log.getRecordId(),
                log.getOperation(),
                log.getChangedBy(),
                log.getChangedAt(),
                log.getOldData(),
                log.getNewData()
        );
    }
}