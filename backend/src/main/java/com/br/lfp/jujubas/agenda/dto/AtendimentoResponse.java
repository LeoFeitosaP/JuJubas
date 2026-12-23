package com.br.lfp.jujubas.agenda.dto;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Representação pública de saída de atendimento sem expor entidades JPA nem dados da proprietária.
 */
public record AtendimentoResponse(
        Long id,
        LocalDateTime dataHora,
        StatusAtendimento status,
        BigDecimal valorTotal,
        String anotacoesTecnicas,
        ClienteResumoResponse cliente,
        List<ItemAtendimentoResponse> itens) {

    public static AtendimentoResponse from(Atendimento atendimento) {
        List<ItemAtendimentoResponse> itensOrdenados = atendimento.getItens().stream()
                .sorted(Comparator.comparing(
                        ItemAtendimento::getId,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(ItemAtendimentoResponse::from)
                .toList();

        return new AtendimentoResponse(
                atendimento.getId(),
                atendimento.getDataHora(),
                atendimento.getStatus(),
                atendimento.getValorTotal(),
                atendimento.getAnotacoesTecnicas(),
                ClienteResumoResponse.from(atendimento.getCliente()),
                itensOrdenados);
    }
}
