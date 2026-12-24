package com.br.lfp.jujubas.financeiro.dto;

import com.br.lfp.jujubas.financeiro.entity.Despesa;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Representação pública de saída de despesa sem expor a entidade JPA nem dados da proprietária.
 */
public record DespesaResponse(
        Long id,
        String descricao,
        BigDecimal valor,
        LocalDate data,
        String categoria) {

    public static DespesaResponse from(Despesa despesa) {
        return new DespesaResponse(
                despesa.getId(),
                despesa.getDescricao(),
                despesa.getValor(),
                despesa.getData(),
                despesa.getCategoria());
    }
}
