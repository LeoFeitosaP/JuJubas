package com.br.lfp.jujubas.agenda.repository;

import java.time.LocalDateTime;

/**
 * Projeção interna leve retornada pela query consolidada de elegibilidade
 * de retornos pendentes (nunca exposta diretamente nos controllers).
 */
public record RetornoPendenteCandidato(
        Long clienteId,
        String nome,
        String telefone,
        Long servicoId,
        String categoria,
        String nomeVariacao,
        Integer diasRecorrencia,
        Long atendimentoId,
        LocalDateTime dataHora) {
}
