package com.br.lfp.jujubas.auth.dto;

import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;

/**
 * Estrutura padronizada de resposta de erro da API.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldValidationError> fieldErrors) {

    public static ApiErrorResponse of(HttpStatus status, String message, String path) {
        return new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path,
                List.of());
    }

    public static ApiErrorResponse ofValidation(
            String message, String path, List<FieldValidationError> fieldErrors) {
        return new ApiErrorResponse(
                Instant.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                message,
                path,
                fieldErrors == null ? List.of() : List.copyOf(fieldErrors));
    }

    public record FieldValidationError(String field, String message) {
    }
}
