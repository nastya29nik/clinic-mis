package com.clinic.mis.scheduling.service;

import com.clinic.mis.scheduling.dto.PeakLoadResponse;
import com.clinic.mis.scheduling.dto.RoomUtilizationResponse;
import com.clinic.mis.scheduling.repository.SchedulingAnalyticsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SchedulingAnalyticsService {

    private final SchedulingAnalyticsRepository analyticsRepository;

    public SchedulingAnalyticsService(SchedulingAnalyticsRepository analyticsRepository) {
        this.analyticsRepository = analyticsRepository;
    }

    @Transactional(readOnly = true)
    public List<RoomUtilizationResponse> getRoomUtilization(LocalDate dateFrom,
                                                            LocalDate dateTo,
                                                            long minPlannedMinutes) {
        validatePeriod(dateFrom, dateTo);
        if (minPlannedMinutes < 0) {
            throw new IllegalArgumentException("Минимальное плановое время не может быть отрицательным");
        }
        return analyticsRepository.getRoomUtilization(dateFrom, dateTo, minPlannedMinutes);
    }

    @Transactional(readOnly = true)
    public List<PeakLoadResponse> getPeakHoursBySpecialization(LocalDate dateFrom,
                                                               LocalDate dateTo,
                                                               long minVisits) {
        validatePeriod(dateFrom, dateTo);
        if (minVisits < 1) {
            throw new IllegalArgumentException("Минимальное число визитов должно быть не меньше 1");
        }
        return analyticsRepository.getPeakHoursBySpecialization(dateFrom, dateTo, minVisits);
    }

    private void validatePeriod(LocalDate dateFrom, LocalDate dateTo) {
        if (dateTo.isBefore(dateFrom)) {
            throw new IllegalArgumentException("Дата окончания не может быть раньше даты начала");
        }
        if (ChronoUnit.DAYS.between(dateFrom, dateTo) > 366) {
            throw new IllegalArgumentException("Период отчёта не может превышать 366 дней");
        }
    }
}
