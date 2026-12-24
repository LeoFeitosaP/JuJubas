package com.br.lfp.jujubas.agenda.repository;

import java.math.BigDecimal;

/**
 * Projeção agregada somente leitura de atendimentos concluídos no período.
 */
public record FaturamentoConcluidoResumo(
        Long quantidadeAtendimentosConcluidos,
        BigDecimal faturamentoBruto
) {
}
