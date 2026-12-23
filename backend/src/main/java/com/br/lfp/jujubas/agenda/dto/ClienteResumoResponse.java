package com.br.lfp.jujubas.agenda.dto;

import com.br.lfp.jujubas.cliente.entity.Cliente;

/**
 * Dados resumidos da cliente exibidos nas representações de saída da agenda.
 */
public record ClienteResumoResponse(
        Long id,
        String nome,
        String telefone) {

    public static ClienteResumoResponse from(Cliente cliente) {
        return new ClienteResumoResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getTelefone());
    }
}
