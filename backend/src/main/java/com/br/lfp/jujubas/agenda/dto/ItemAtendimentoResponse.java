package com.br.lfp.jujubas.agenda.dto;

import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.catalogo.entity.Servico;

import java.math.BigDecimal;

/**
 * Representação pública de um item de serviço vinculado ao atendimento.
 */
public record ItemAtendimentoResponse(
        Long id,
        Long servicoId,
        String categoria,
        String nomeVariacao,
        BigDecimal precoPraticado) {

    public static ItemAtendimentoResponse from(ItemAtendimento item) {
        Servico servico = item.getServico();
        return new ItemAtendimentoResponse(
                item.getId(),
                servico.getId(),
                servico.getCategoria(),
                servico.getNomeVariacao(),
                item.getPrecoPraticado());
    }
}
