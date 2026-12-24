package com.br.lfp.jujubas.financeiro.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de saída consolidado do resumo financeiro por período (60% salão / 40% profissional e abatimento de despesas).
 */
public record ResumoFinanceiroResponse(
        LocalDate dataInicio,
        LocalDate dataFim,
        long quantidadeAtendimentosConcluidos,
        BigDecimal faturamentoBruto,
        BigDecimal valorSalao,
        BigDecimal valorProfissional,
        BigDecimal totalDespesas,
        BigDecimal saldoLiquido
) {
}
