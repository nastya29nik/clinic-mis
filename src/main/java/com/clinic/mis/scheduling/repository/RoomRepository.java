package com.clinic.mis.scheduling.repository;

import com.clinic.mis.scheduling.entity.Room;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Long> {
    Page<Room> findByIsActive(Boolean isActive, Pageable pageable);
}