package com.clinic.mis.scheduling.service;

import com.clinic.mis.scheduling.dto.ScheduleBatchImportResponse;
import com.clinic.mis.scheduling.dto.ScheduleImportError;
import com.clinic.mis.scheduling.entity.DoctorSchedule;
import com.clinic.mis.scheduling.entity.Employee;
import com.clinic.mis.scheduling.entity.EmployeeRole;
import com.clinic.mis.scheduling.entity.Room;
import com.clinic.mis.scheduling.repository.DoctorScheduleRepository;
import com.clinic.mis.scheduling.repository.EmployeeRepository;
import com.clinic.mis.scheduling.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class ScheduleImportService {

    private final DoctorScheduleRepository scheduleRepository;
    private final EmployeeRepository employeeRepository;
    private final RoomRepository roomRepository;
    private final TransactionTemplate transactionTemplate;

    public ScheduleImportService(DoctorScheduleRepository scheduleRepository,
                                 EmployeeRepository employeeRepository,
                                 RoomRepository roomRepository,
                                 TransactionTemplate transactionTemplate) {
        this.scheduleRepository = scheduleRepository;
        this.employeeRepository = employeeRepository;
        this.roomRepository = roomRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public ScheduleBatchImportResponse importCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Файл для импорта не должен быть пустым");
        }

        List<ScheduleImportError> errors = new ArrayList<>();
        int totalRows = 0;
        int importedCount = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String lower = trimmed.toLowerCase();
                if (lineNumber == 1 && (lower.startsWith("employeelogin") || lower.startsWith("employee_login"))) {
                    continue;
                }

                totalRows++;
                try {
                    transactionTemplate.executeWithoutResult(status -> importSingleRow(trimmed));
                    importedCount++;
                } catch (Exception ex) {
                    errors.add(new ScheduleImportError(lineNumber, trimmed, resolveErrorMessage(ex)));
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Не удалось прочитать CSV-файл: " + e.getMessage());
        }

        return new ScheduleBatchImportResponse(totalRows, importedCount, errors.size(), errors);
    }

    private void importSingleRow(String row) {
        String[] parts = row.split("[,;]");
        if (parts.length != 5) {
            throw new IllegalArgumentException(
                    "Ожидается 5 колонок: employeeLogin,roomNumber,dayOfWeek,startTime,endTime");
        }

        String login = parts[0].trim();
        String roomNumber = parts[1].trim();
        int dayOfWeek = parseDayOfWeek(parts[2].trim());
        LocalTime startTime = parseTime(parts[3].trim(), "startTime");
        LocalTime endTime = parseTime(parts[4].trim(), "endTime");

        Employee employee = employeeRepository.findByLogin(login)
                .orElseThrow(() -> new IllegalArgumentException("Сотрудник с login='" + login + "' не найден"));
        if (!Boolean.TRUE.equals(employee.getIsActive())) {
            throw new IllegalArgumentException("Сотрудник '" + login + "' в архиве");
        }
        if (employee.getRole() == EmployeeRole.ADMIN) {
            throw new IllegalArgumentException("Администратору '" + login + "' нельзя назначить врачебную смену");
        }

        Room room = roomRepository.findByRoomNumber(roomNumber)
                .orElseThrow(() -> new IllegalArgumentException("Кабинет '" + roomNumber + "' не найден"));
        if (!Boolean.TRUE.equals(room.getIsActive())) {
            throw new IllegalArgumentException("Кабинет '" + roomNumber + "' в архиве");
        }

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setEmployee(employee);
        schedule.setRoom(room);
        schedule.setDayOfWeek(dayOfWeek);
        schedule.setStartTime(startTime);
        schedule.setEndTime(endTime);

        scheduleRepository.saveAndFlush(schedule);
    }

    private int parseDayOfWeek(String raw) {
        try {
            int day = Integer.parseInt(raw);
            if (day < 1 || day > 7) {
                throw new IllegalArgumentException("dayOfWeek должен быть от 1 до 7, получено: " + raw);
            }
            return day;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Некорректное число dayOfWeek: '" + raw + "'");
        }
    }

    private LocalTime parseTime(String raw, String fieldName) {
        try {
            return LocalTime.parse(raw);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Некорректный формат времени " + fieldName + " (ожидается HH:mm): '" + raw + "'");
        }
    }

    private String resolveErrorMessage(Exception ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlEx && sqlEx.getSQLState() != null) {
                return switch (sqlEx.getSQLState()) {
                    case "23P01" -> "Пересечение смены врача или кабинета";
                    case "23514" -> "Время окончания должно быть позже времени начала";
                    default -> sqlEx.getMessage();
                };
            }
            current = current.getCause();
        }
        return ex.getMessage();
    }
}
