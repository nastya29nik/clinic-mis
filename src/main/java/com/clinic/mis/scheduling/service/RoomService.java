package com.clinic.mis.scheduling.service;

import com.clinic.mis.common.PaginationUtils;
import com.clinic.mis.exception.ResourceNotFoundException;
import com.clinic.mis.scheduling.dto.RoomRequest;
import com.clinic.mis.scheduling.dto.RoomResponse;
import com.clinic.mis.scheduling.entity.Room;
import com.clinic.mis.scheduling.repository.RoomRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoomService {

    private final RoomRepository roomRepository;

    public RoomService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    @Transactional(readOnly = true)
    public Page<RoomResponse> findAll(Integer floor, Boolean active, Pageable pageable) {
        Specification<Room> spec = (root, query, cb) -> cb.conjunction();
        if (floor != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("floor"), floor));
        }
        if (active != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("isActive"), active));
        }
        Pageable stable = PaginationUtils.withStableIdSort(pageable);
        return roomRepository.findAll(spec, stable).map(RoomResponse::from);
    }

    @Transactional(readOnly = true)
    public RoomResponse findById(Long id) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Кабинет с id=" + id + " не найден"));
        return RoomResponse.from(room);
    }

    @Transactional
    public RoomResponse create(RoomRequest request) {
        Room room = new Room();
        room.setRoomNumber(request.roomNumber().trim());
        room.setFloor(request.floor());
        room.setPurpose(request.purpose().trim());
        room.setIsActive(true);
        return RoomResponse.from(roomRepository.save(room));
    }

    @Transactional
    public RoomResponse update(Long id, RoomRequest request) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Кабинет с id=" + id + " не найден"));
        room.setRoomNumber(request.roomNumber().trim());
        room.setFloor(request.floor());
        room.setPurpose(request.purpose().trim());
        return RoomResponse.from(roomRepository.save(room));
    }

    @Transactional
    public void archive(Long id) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Кабинет с id=" + id + " не найден"));
        room.setIsActive(false);
        roomRepository.save(room);
    }
}
