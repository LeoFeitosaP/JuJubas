package com.br.lfp.jujubas.catalogo.exception;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.catalogo.controller.ServicoController;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Tratamento específico de erros de parâmetro de rota no módulo do catálogo de serviços.
 */
@RestControllerAdvice(assignableTypes = ServicoController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServicoExceptionHandler {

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
