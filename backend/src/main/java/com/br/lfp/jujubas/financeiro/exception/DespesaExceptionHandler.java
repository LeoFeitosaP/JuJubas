package com.br.lfp.jujubas.financeiro.exception;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.financeiro.controller.DespesaController;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Tratamento específico de erros de filtro e parâmetros de rota/query no módulo financeiro (despesas).
 */
@RestControllerAdvice(assignableTypes = DespesaController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DespesaExceptionHandler {

    @ExceptionHandler(InvalidDespesaFilterException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidFilter(
            InvalidDespesaFilterException ex, HttpServletRequest request) {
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
