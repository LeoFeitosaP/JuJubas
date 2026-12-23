package com.br.lfp.jujubas.agenda.dto;

/**
 * Payload de entrada para registrar, atualizar ou limpar as anotações técnicas
 * (ficha técnica) de um atendimento.
 */
public record AtualizarAnotacoesTecnicasRequest(String anotacoesTecnicas) {
}
