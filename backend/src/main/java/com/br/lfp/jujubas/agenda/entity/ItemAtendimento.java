package com.br.lfp.jujubas.agenda.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import com.br.lfp.jujubas.catalogo.entity.Servico;

/**
 * Item de serviço executado em um atendimento, preservando o preço praticado na
 * ocasião.
 */
@Entity
@Table(name = "item_atendimento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = { "atendimento", "servico" })
public class ItemAtendimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "servico_id", nullable = false)
    private Servico servico;

    @NotNull
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    @Column(name = "preco_praticado", nullable = false, precision = 10, scale = 2)
    private BigDecimal precoPraticado;

    /**
     * Registra um item de atendimento preservando uma fotografia independente do
     * preço praticado (valor específico informado ou cópia do precoPadrao vigente).
     */
    public static ItemAtendimento registrar(Servico servico, BigDecimal precoInformado) {
        Objects.requireNonNull(servico, "Serviço do item de atendimento é obrigatório.");
        BigDecimal precoBase = precoInformado != null
                ? precoInformado
                : Objects.requireNonNull(servico.getPrecoPadrao(), "Preço padrão do serviço é obrigatório.");

        if (precoBase.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Preço praticado não pode ser negativo.");
        }

        BigDecimal precoFotografado = precoBase.setScale(2, RoundingMode.UNNECESSARY);
        if (precoFotografado.precision() - precoFotografado.scale() > 8) {
            throw new IllegalArgumentException(
                    "Preço praticado deve ter no máximo 8 dígitos inteiros e 2 casas decimais.");
        }

        return ItemAtendimento.builder()
                .servico(servico)
                .precoPraticado(precoFotografado)
                .build();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ItemAtendimento other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
