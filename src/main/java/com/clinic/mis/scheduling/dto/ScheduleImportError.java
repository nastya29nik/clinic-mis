package com.clinic.mis.scheduling.dto;

public record ScheduleImportError(
        int rowNumber,
        String rawRow,
        String error
) {
}
