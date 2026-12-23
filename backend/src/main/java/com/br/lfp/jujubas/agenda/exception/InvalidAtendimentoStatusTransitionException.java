package com.br.lfp.jujubas.agenda.exception;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;

/**
 * Exceção de domínio lançada ao tentar executar uma transição de status inválida no atendimento.
 */
public class InvalidAtendimentoStatusTransitionException extends RuntimeException {

    private final StatusAtendimento statusAtual;
    private final StatusAtendimento statusDestino;

    public InvalidAtendimentoStatusTransitionException(
            StatusAtendimento statusAtual,
            StatusAtendimento statusDestino) {
        super(String.format(
                "Transição de status inválida: não é permitido alterar um atendimento de %s para %s.",
                statusAtual,
                statusDestino));
        this.statusAtual = statusAtual;
        this.statusDestino = statusDestino;
    }

    public StatusAtendimento getStatusAtual() {
        return statusAtual;
    }

    public StatusAtendimento getStatusDestino() {
        return statusDestino;
    }
}
