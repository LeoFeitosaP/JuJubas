package com.br.lfp.jujubas.cliente.exception;

/**
 * Sinaliza valor inválido ou em branco no parâmetro {@code periodo} da consulta de aniversariantes.
 */
public class InvalidAniversariantePeriodoException extends RuntimeException {

    public InvalidAniversariantePeriodoException(String message) {
        super(message);
    }
}
