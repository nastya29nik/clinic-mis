package com.clinic.mis.emr.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Immutable
@Table(name = "audit_log")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "table_name", nullable = false, length = 50)
    private String tableName;

    @Column(name = "record_id", nullable = false)
    private Long recordId;

    @Column(name = "operation", nullable = false, length = 10)
    private String operation;

    @Column(name = "changed_by", nullable = false, length = 50)
    private String changedBy;

    @Column(name = "changed_at", nullable = false)
    private OffsetDateTime changedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_data", columnDefinition = "jsonb")
    private Map<String, Object> oldData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_data", columnDefinition = "jsonb")
    private Map<String, Object> newData;

    protected AuditLog() {
    }

    public Long getId() { return id; }

    public String getTableName() { return tableName; }

    public Long getRecordId() { return recordId; }

    public String getOperation() { return operation; }

    public String getChangedBy() { return changedBy; }

    public OffsetDateTime getChangedAt() { return changedAt; }

    public Map<String, Object> getOldData() { return oldData; }

    public Map<String, Object> getNewData() { return newData; }
}