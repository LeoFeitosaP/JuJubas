package com.br.lfp.jujubas.catalogo.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Payload de entrada para cadastro e atualização de serviço do catálogo.
 */
public record ServicoRequest(
        @NotBlank(message = "Categoria do serviço é obrigatória.")
        @Size(max = 150, message = "Categoria do serviço deve ter no máximo 150 caracteres.")
        String categoria,

        @NotBlank(message = "Nome/variação do serviço é obrigatório.")
        @Size(max = 150, message = "Nome/variação do serviço deve ter no máximo 150 caracteres.")
        String nomeVariacao,

        @NotNull(message = "Preço padrão do serviço é obrigatório.")
        @PositiveOrZero(message = "Preço padrão não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "Preço padrão deve ter no máximo 8 dígitos inteiros e 2 casas decimais.")
        BigDecimal precoPadrao,

        @Positive(message = "Dias de recorrência deve ser um número inteiro positivo.")
        Integer diasRecorrencia) {
}
