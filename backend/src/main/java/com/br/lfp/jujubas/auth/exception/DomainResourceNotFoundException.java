package com.br.lfp.jujubas.auth.exception;

/**
 * Exceção anti-enumeração lançada quando um recurso não existe ou pertence a outra cabeleireira.
 */
public class DomainResourceNotFoundException extends RuntimeException {

    public DomainResourceNotFoundException(String resourceName) {
        super(resourceName + " não encontrado.");
    }
}
