package com.br.lfp.jujubas.auth.exception;

/**
 * Exceção lançada quando o cadastro público está desabilitado na configuração do ambiente.
 */
public class RegistrationDisabledException extends RuntimeException {

    public RegistrationDisabledException(String message) {
        super(message);
    }
}
