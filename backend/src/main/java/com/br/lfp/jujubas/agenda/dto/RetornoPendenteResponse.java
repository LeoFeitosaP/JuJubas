package com.br.lfp.jujubas.agenda.dto;

import java.time.LocalDate;

/**
 * Representação pública de um alerta de retorno pendente para o Dashboard inicial,
 * sem expor entidades JPA nem dados da conta proprietária.
 */
public record RetornoPendenteResponse(
        Long clienteId,
        String nome,
        String telefone,
        Long servicoId,
        String categoria,
        String nomeVariacao,
        Integer diasRecorrencia,
        LocalDate dataUltimoAtendimento,
        LocalDate dataPrevistaRetorno,
        Long diasEmAtraso) {
}
