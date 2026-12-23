package com.br.lfp.jujubas.agenda.dto;

/**
 * Payload opcional de entrada para conclusão de atendimento com registro de anotações técnicas.
 */
public record ConcluirAtendimentoRequest(String anotacoesTecnicas) {
}
