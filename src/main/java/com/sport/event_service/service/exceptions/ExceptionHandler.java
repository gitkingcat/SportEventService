package com.sport.event_service.service.exceptions;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;

@RestControllerAdvice
public class ExceptionHandler {

    @org.springframework.web.bind.annotation.ExceptionHandler(EventNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleEventNotFoundException(EventNotFoundException exception, HttpServletRequest request) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(generateResponseMessage(exception.getMessage(), HttpStatus.NOT_FOUND, request.getRequestURI()));
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidStatusTransitionException(InvalidStatusTransitionException exception, HttpServletRequest request) {
        return ResponseEntity
                .badRequest()
                .body(generateResponseMessage(exception.getMessage(), HttpStatus.BAD_REQUEST, request.getRequestURI()));
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException exception, HttpServletRequest request) {
        return ResponseEntity
                .badRequest()
                .body(generateResponseMessage(exception.getMessage(), HttpStatus.BAD_REQUEST, request.getRequestURI()));
    }

    private ErrorResponse generateResponseMessage(String message, HttpStatus status, String path) {
        return ErrorResponse.builder()
                .message(message)
                .status(status.value())
                .timestamp(LocalDateTime.now())
                .path(path)
                .build();
    }
}
