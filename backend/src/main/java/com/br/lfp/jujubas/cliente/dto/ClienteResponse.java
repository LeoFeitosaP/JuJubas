package com.br.lfp.jujubas.cliente.dto;

import com.br.lfp.jujubas.cliente.entity.Cliente;

import java.time.LocalDate;

/**
 * Representação pública de saída de cliente sem expor a entidade JPA nem dados da proprietária.
 */
public record ClienteResponse(
        Long id,
        String nome,
        String telefone,
        LocalDate dataNascimento,
        String observacoesGerais) {

    public static ClienteResponse from(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getTelefone(),
                cliente.getDataNascimento(),
                cliente.getObservacoesGerais());
    }
}
