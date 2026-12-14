package com.br.lfp.jujubas.auth.exception;

/**
 * Exceção lançada quando já existe conta cadastrada com o mesmo e-mail normalizado.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
