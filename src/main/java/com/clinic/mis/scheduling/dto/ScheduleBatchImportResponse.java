package com.clinic.mis.scheduling.dto;

import java.util.List;

public record ScheduleBatchImportResponse(
        int totalRows,
        int importedCount,
        int failedCount,
        List<ScheduleImportError> errors
) {
}