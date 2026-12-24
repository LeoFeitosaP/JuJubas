package com.br.lfp.jujubas.cliente.dto;

import java.time.LocalDate;

/**
 * Representação pública de saída de uma aniversariante para o Dashboard e atalhos rápidos de WhatsApp,
 * sem expor a entidade JPA {@code Cliente} nem dados internos da conta proprietária.
 */
public record AniversarianteResponse(
        Long id,
        String nome,
        String telefone,
        LocalDate dataNascimento,
        String diaAniversario,
        boolean aniversarioHoje) {
}
