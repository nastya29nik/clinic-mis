package com.clinic.mis.scheduling.dto;

import com.clinic.mis.scheduling.entity.Room;

public record RoomResponse(
        Long id,
        String roomNumber,
        Integer floor,
        String purpose,
        Boolean isActive
) {
    public static RoomResponse from(Room entity) {
        return new RoomResponse(
                entity.getId(),
                entity.getRoomNumber(),
                entity.getFloor(),
                entity.getPurpose(),
                entity.getIsActive()
        );
    }
}
