package com.br.lfp.jujubas.financeiro.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Payload de entrada para cadastro e atualização de despesa operacional do salão.
 */
public record DespesaRequest(
        @NotBlank(message = "Descrição da despesa é obrigatória.")
        @Size(max = 255, message = "Descrição da despesa deve ter no máximo 255 caracteres.")
        String descricao,

        @NotNull(message = "Valor da despesa é obrigatório.")
        @DecimalMin(value = "0.01", message = "Valor da despesa deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "Valor da despesa deve ter no máximo 8 dígitos inteiros e 2 casas decimais.")
        BigDecimal valor,

        @NotNull(message = "Data da despesa é obrigatória.")
        LocalDate data,

        @NotBlank(message = "Categoria da despesa é obrigatória.")
        @Size(max = 100, message = "Categoria da despesa deve ter no máximo 100 caracteres.")
        String categoria) {
}
