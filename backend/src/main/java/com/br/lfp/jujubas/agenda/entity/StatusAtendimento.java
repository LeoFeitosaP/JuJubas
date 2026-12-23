package com.br.lfp.jujubas.agenda.entity;

/**
 * Estados válidos do ciclo de vida de um atendimento no salão.
 */
public enum StatusAtendimento {
    AGENDADO,
    CONCLUIDO,
    CANCELADO;

    /**
     * Valida se o estado atual permite transitar para o estado de destino.
     * Apenas {@code AGENDADO -> CONCLUIDO} e {@code AGENDADO -> CANCELADO} são permitidos.
     */
    public boolean podeTransitarPara(StatusAtendimento destino) {
        return this == AGENDADO && (destino == CONCLUIDO || destino == CANCELADO);
    }
}
