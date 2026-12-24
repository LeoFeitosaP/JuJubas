package com.br.lfp.jujubas.financeiro.exception;

/**
 * Exceção de domínio lançada quando filtros de consulta de despesas são inconsistentes (ex.: inicio > fim).
 */
public class InvalidDespesaFilterException extends RuntimeException {

    public InvalidDespesaFilterException(String message) {
        super(message);
    }
}
