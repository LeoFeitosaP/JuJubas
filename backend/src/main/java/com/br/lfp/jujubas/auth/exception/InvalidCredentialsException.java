package com.br.lfp.jujubas.auth.exception;

/**
 * Exceção lançada em falhas de autenticação sem revelar qual dado divergiu.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Credenciais inválidas.");
    }

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
