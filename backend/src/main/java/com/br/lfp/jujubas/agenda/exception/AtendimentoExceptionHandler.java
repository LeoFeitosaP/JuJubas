package com.br.lfp.jujubas.agenda.exception;

import com.br.lfp.jujubas.agenda.controller.AtendimentoController;
import com.br.lfp.jujubas.agenda.controller.ClienteHistoricoController;
import com.br.lfp.jujubas.agenda.controller.RetornoPendenteController;
import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Tratamento específico de erros de filtro e parâmetros de rota/query no módulo de agenda.
 */
@RestControllerAdvice(assignableTypes = {
        AtendimentoController.class,
        ClienteHistoricoController.class,
        RetornoPendenteController.class
})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AtendimentoExceptionHandler {

    @ExceptionHandler(InvalidAgendaFilterException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidFilter(
            InvalidAgendaFilterException ex, HttpServletRequest request) {
        return ResponseEntity.badRequest()
                .body(ApiErrorResponse.of(
                        HttpStatus.BAD_REQUEST,
                        ex.getMessage(),
                        request.getRequestURI()));
    }

    @ExceptionHandler(InvalidAtendimentoStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidStatusTransition(
            InvalidAtendimentoStatusTransitionException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiErrorResponse.of(
                        HttpStatus.CONFLICT,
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
