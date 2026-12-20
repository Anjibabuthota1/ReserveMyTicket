package com.reservemyticket.exception;

import com.reservemyticket.util.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, String>> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.status())
            .body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(SQLException.class)
    ResponseEntity<Map<String, String>> handleSQLException(SQLException exception) {
        exception.printStackTrace(System.err);
        boolean duplicate = "23000".equals(exception.getSQLState());
        String message = duplicate
            ? "A record with those details already exists"
            : "Database operation failed";
        return ResponseEntity.status(duplicate ? HttpStatus.CONFLICT : HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Map.of("message", message));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> handleException(Exception exception) {
        exception.printStackTrace(System.err);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(Map.of("message", "The server could not complete the request"));
    }
}
