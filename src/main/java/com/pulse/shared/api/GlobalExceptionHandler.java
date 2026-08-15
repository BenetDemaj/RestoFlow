package com.pulse.shared.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        return build(HttpStatus.BAD_REQUEST, "Kërkesë e pavlefshme",
                ex.getMessage(), "invalid-request");
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicate(DuplicateResourceException ex) {
        return build(HttpStatus.CONFLICT, "Konflikt", ex.getMessage(), "duplicate-resource");
    }
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            org.springframework.security.access.AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "Nuk keni të drejtë",
                "Roli juaj nuk e lejon këtë veprim", "access-denied");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "Nuk u gjet", ex.getMessage(), "not-found");
    }

    @ExceptionHandler(DateTimeException.class)
    public ProblemDetail handleDateTime(DateTimeException ex) {
        return build(HttpStatus.BAD_REQUEST, "Të dhëna të pavlefshme",
                ex.getMessage(), "invalid-datetime");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));

        ProblemDetail problem = build(HttpStatus.BAD_REQUEST,
                "Të dhëna të pavlefshme",
                "Një ose më shumë fusha nuk janë të vlefshme",
                "validation-failed");
        problem.setProperty("errors", errors);
        return problem;
    }
    @ExceptionHandler(org.springframework.security.authentication.BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(
            org.springframework.security.authentication.BadCredentialsException ex) {
        return build(HttpStatus.UNAUTHORIZED, "Kredenciale të pasakta",
                ex.getMessage(), "bad-credentials");
    }

    @ExceptionHandler(org.springframework.security.authentication.LockedException.class)
    public ProblemDetail handleLocked(
            org.springframework.security.authentication.LockedException ex) {
        return build(HttpStatus.LOCKED, "Llogaria e bllokuar",
                ex.getMessage(), "account-locked");
    }
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail handleIllegalState(IllegalStateException ex) {
        return build(HttpStatus.CONFLICT, "Veprim i palejuar",
                ex.getMessage(), "invalid-state");
    }

    private ProblemDetail build(HttpStatus status, String title, String detail, String type) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://pulse.dev/errors/" + type));
        problem.setProperty("timestamp", OffsetDateTime.now());
        return problem;
    }
}