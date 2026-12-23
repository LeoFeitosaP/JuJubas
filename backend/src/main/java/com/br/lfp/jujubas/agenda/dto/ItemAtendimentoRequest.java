package com.br.lfp.jujubas.agenda.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Item de serviço solicitado na criação de um atendimento, com preço praticado
 * específico opcional (na ausência, copia o preço padrão vigente do catálogo).
 */
public record ItemAtendimentoRequest(
        @NotNull(message = "Identificador do serviço é obrigatório.")
        Long servicoId,

        @PositiveOrZero(message = "Preço praticado não pode ser negativo.")
        @Digits(integer = 8, fraction = 2,
                message = "Preço praticado deve ter no máximo 8 dígitos inteiros e 2 casas decimais.")
        BigDecimal precoPraticado) {

    public ItemAtendimentoRequest(Long servicoId) {
        this(servicoId, null);
    }
}
