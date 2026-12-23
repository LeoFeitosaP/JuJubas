package com.br.lfp.jujubas.agenda.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Item de serviço solicitado na criação de um atendimento.
 */
public record ItemAtendimentoRequest(
        @NotNull(message = "Identificador do serviço é obrigatório.")
        Long servicoId) {
}
