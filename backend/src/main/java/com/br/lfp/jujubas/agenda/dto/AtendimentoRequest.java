package com.br.lfp.jujubas.agenda.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Payload de entrada para agendamento de um novo atendimento.
 */
public record AtendimentoRequest(
        @NotNull(message = "Cliente do atendimento é obrigatória.")
        Long clienteId,

        @NotNull(message = "Data e hora do atendimento são obrigatórias.")
        LocalDateTime dataHora,

        @NotEmpty(message = "Informe ao menos um serviço para o atendimento.")
        List<@NotNull(message = "Item de serviço não pode ser nulo.") @Valid ItemAtendimentoRequest> servicos) {
}
