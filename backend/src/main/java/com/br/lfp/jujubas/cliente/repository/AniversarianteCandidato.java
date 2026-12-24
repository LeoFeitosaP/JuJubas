package com.br.lfp.jujubas.cliente.repository;

import java.time.LocalDate;

/**
 * Projeção leve de leitura retornada pela query JPQL de aniversariantes no módulo {@code cliente}.
 * Nunca exposta diretamente pelo controller.
 */
public record AniversarianteCandidato(
        Long id,
        String nome,
        String telefone,
        LocalDate dataNascimento) {
}
