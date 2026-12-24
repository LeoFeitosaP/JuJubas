package com.br.lfp.jujubas.financeiro.exception;

/**
 * Exceção lançada quando os parâmetros de período do resumo financeiro são inválidos ou incompletos.
 */
public class InvalidResumoFinanceiroFilterException extends RuntimeException {

    public InvalidResumoFinanceiroFilterException(String message) {
        super(message);
    }
}
