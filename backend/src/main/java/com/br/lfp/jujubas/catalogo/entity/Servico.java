package com.br.lfp.jujubas.catalogo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

import com.br.lfp.jujubas.auth.entity.Usuario;

/**
 * Serviço e variação oferecidos no catálogo do salão, com preço padrão e
 * recorrência opcional.
 */
@Entity
@Table(name = "servico")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "usuario")
public class Servico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotBlank
    @Size(max = 150)
    @Column(name = "categoria", nullable = false, length = 150)
    private String categoria;

    @NotBlank
    @Size(max = 150)
    @Column(name = "nome_variacao", nullable = false, length = 150)
    private String nomeVariacao;

    @NotNull
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    @Column(name = "preco_padrao", nullable = false, precision = 10, scale = 2)
    private BigDecimal precoPadrao;

    @Positive
    @Column(name = "dias_recorrencia")
    private Integer diasRecorrencia;

    @Builder.Default
    @NotNull
    @Column(name = "ativo", nullable = false)
    private Boolean ativo = Boolean.TRUE;

    @PrePersist
    void prePersist() {
        if (ativo == null) {
            ativo = Boolean.TRUE;
        }
    }

    public void inativar() {
        this.ativo = Boolean.FALSE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Servico other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
