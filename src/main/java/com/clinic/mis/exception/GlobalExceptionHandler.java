package com.clinic.mis.exception;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiError> handleIllegalState(IllegalStateException ex) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return buildResponse(HttpStatus.FORBIDDEN, "Недостаточно прав для выполнения операции");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ApiError body = new ApiError(
                OffsetDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Ошибка валидации входных данных",
                errors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiError> handleDatabaseError(DataAccessException ex) {
        SQLException sqlEx = findSqlException(ex);
        if (sqlEx != null && sqlEx.getSQLState() != null) {
            return switch (sqlEx.getSQLState()) {
                case "23P01" -> buildResponse(HttpStatus.CONFLICT,
                        "Конфликт временного интервала: пересечение смен, кабинета или записи на приём");
                case "23505" -> buildResponse(HttpStatus.CONFLICT,
                        "Нарушение уникальности: запись с такими данными уже существует");
                case "23503", "23001" -> buildResponse(HttpStatus.CONFLICT,
                        "Операция невозможна: нарушена ссылочная целостность (связанные записи)");
                case "23514" -> buildResponse(HttpStatus.BAD_REQUEST,
                        "Данные не соответствуют бизнес-ограничениям (CHECK)");
                case "40001", "40P01", "55P03" -> buildResponse(HttpStatus.CONFLICT,
                        "Конфликт конкурентного доступа к данным. Повторите запрос");
                case "P0001" -> buildResponse(HttpStatus.BAD_REQUEST, extractPgMessage(sqlEx));
                default -> buildResponse(HttpStatus.BAD_REQUEST, "Ошибка базы данных: " + extractPgMessage(sqlEx));
            };
        }
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка при работе с базой данных");
    }

    private SQLException findSqlException(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof SQLException sqlEx) {
                return sqlEx;
            }
            current = current.getCause();
        }
        return null;
    }

    private String extractPgMessage(SQLException sqlEx) {
        String msg = sqlEx.getMessage();
        if (msg == null) {
            return "Нарушено правило на стороне БД";
        }
        int whereIdx = msg.indexOf("\n  Where:");
        if (whereIdx < 0) {
            whereIdx = msg.indexOf("\n  Где:");
        }
        if (whereIdx > 0) {
            msg = msg.substring(0, whereIdx);
        }
        return msg.replaceFirst("^(ERROR|ОШИБКА):\\s*", "").trim();
    }

    private ResponseEntity<ApiError> buildResponse(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ApiError(status.value(), status.getReasonPhrase(), message));
    }
}
