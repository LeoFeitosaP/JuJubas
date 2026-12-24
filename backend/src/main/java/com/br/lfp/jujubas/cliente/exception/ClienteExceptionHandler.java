package com.br.lfp.jujubas.cliente.exception;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.cliente.controller.AniversarianteController;
import com.br.lfp.jujubas.cliente.controller.ClienteController;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Tratamento específico de erros de parâmetro de rota/query no módulo de clientes.
 */
@RestControllerAdvice(assignableTypes = { ClienteController.class, AniversarianteController.class })
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ClienteExceptionHandler {

    @ExceptionHandler(InvalidAniversariantePeriodoException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAniversariantePeriodo(
            InvalidAniversariantePeriodoException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(ApiErrorResponse.of(
                        HttpStatus.BAD_REQUEST,
                        ex.getMessage(),
                        request.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(ApiErrorResponse.of(
                        HttpStatus.BAD_REQUEST,
                        "Parâmetro inválido: " + ex.getName() + ".",
                        request.getRequestURI()));
    }
}
