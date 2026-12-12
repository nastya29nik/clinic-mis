package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.DoctorSchedule;

import java.time.LocalTime;

public record DoctorScheduleResponse(
        Long id,
        Long employeeId,
        String employeeName,
        Long roomId,
        String roomNumber,
        Integer dayOfWeek,
        LocalTime startTime,
        LocalTime endTime
) {
    public static DoctorScheduleResponse from(DoctorSchedule entity) {
        return new DoctorScheduleResponse(
                entity.getId(),
                entity.getEmployee().getId(),
                entity.getEmployee().getFullName(),
                entity.getRoom().getId(),
                entity.getRoom().getRoomNumber(),
                entity.getDayOfWeek(),
                entity.getStartTime(),
                entity.getEndTime()
        );
    }
}
