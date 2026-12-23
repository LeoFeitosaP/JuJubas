package com.br.lfp.jujubas.agenda.exception;

/**
 * Sinaliza parâmetros de filtro de data ou período inconsistentes ou conflitantes na agenda.
 */
public class InvalidAgendaFilterException extends RuntimeException {

    public InvalidAgendaFilterException(String message) {
        super(message);
    }
}
