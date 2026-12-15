package com.br.lfp.jujubas.cliente.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Payload de entrada para cadastro e atualização cadastral de cliente.
 */
public record ClienteRequest(
        @NotBlank(message = "Nome da cliente é obrigatório.")
        @Size(max = 150, message = "Nome da cliente deve ter no máximo 150 caracteres.")
        String nome,

        @NotBlank(message = "Telefone da cliente é obrigatório.")
        @Size(max = 20, message = "Telefone da cliente deve ter no máximo 20 caracteres.")
        String telefone,

        @PastOrPresent(message = "Data de nascimento não pode ser futura.")
        LocalDate dataNascimento,

        String observacoesGerais) {
}
