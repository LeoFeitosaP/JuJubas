package com.br.lfp.jujubas.catalogo.dto;

import com.br.lfp.jujubas.catalogo.entity.Servico;

import java.math.BigDecimal;

/**
 * Representação pública de saída de serviço do catálogo sem expor a entidade JPA nem dados da proprietária.
 */
public record ServicoResponse(
        Long id,
        String categoria,
        String nomeVariacao,
        BigDecimal precoPadrao,
        Integer diasRecorrencia) {

    public static ServicoResponse from(Servico servico) {
        return new ServicoResponse(
                servico.getId(),
                servico.getCategoria(),
                servico.getNomeVariacao(),
                servico.getPrecoPadrao(),
                servico.getDiasRecorrencia());
    }
}
