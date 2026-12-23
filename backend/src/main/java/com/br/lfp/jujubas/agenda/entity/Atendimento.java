package com.br.lfp.jujubas.agenda.entity;

import com.br.lfp.jujubas.agenda.exception.InvalidAtendimentoStatusTransitionException;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.cliente.entity.Cliente;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Agendamento ou atendimento realizado no salão, com ficha técnica e itens
 * executados.
 */
@Entity
@Table(name = "atendimento")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = { "usuario", "cliente", "itens" })
public class Atendimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @NotNull
    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Builder.Default
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private StatusAtendimento status = StatusAtendimento.AGENDADO;

    @Builder.Default
    @NotNull
    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    @Column(name = "valor_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorTotal = new BigDecimal("0.00");

    @Column(name = "anotacoes_tecnicas", columnDefinition = "TEXT")
    private String anotacoesTecnicas;

    @Builder.Default
    @OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemAtendimento> itens = new ArrayList<>();

    /**
     * Adiciona um item ao atendimento mantendo a referência bidirecional
     * sincronizada.
     */
    public void adicionarItem(ItemAtendimento item) {
        if (item == null) {
            return;
        }
        this.itens.add(item);
        item.setAtendimento(this);
    }

    /**
     * Remove um item do atendimento desfazendo a referência bidirecional para
     * habilitar orphanRemoval.
     */
    public void removerItem(ItemAtendimento item) {
        if (item == null) {
            return;
        }
        this.itens.remove(item);
        item.setAtendimento(null);
    }

    /**
     * Recalcula e atualiza o valorTotal do atendimento como a soma exata dos
     * precoPraticado de todos os itens vinculados, com escala monetária fixa de 2
     * casas decimais e sem arredondamentos intermediários.
     */
    public BigDecimal recalcularValorTotal() {
        BigDecimal soma = new BigDecimal("0.00");
        if (this.itens != null) {
            for (ItemAtendimento item : this.itens) {
                if (item != null && item.getPrecoPraticado() != null) {
                    soma = soma.add(item.getPrecoPraticado());
                }
            }
        }
        BigDecimal normalizado = soma.setScale(2, RoundingMode.UNNECESSARY);
        this.valorTotal = normalizado;
        return normalizado;
    }

    /**
     * Registra, atualiza ou limpa as anotações técnicas (ficha técnica) do atendimento,
     * normalizando textos em branco ou nulos para {@code null}. Permitido em qualquer
     * situação ({@code AGENDADO}, {@code CONCLUIDO} ou {@code CANCELADO}), preservando
     * integralmente status, data/hora, cliente, itens, preços praticados e valor total.
     */
    public void atualizarAnotacoesTecnicas(String anotacoesTecnicas) {
        this.anotacoesTecnicas = normalizarAnotacoesTecnicas(anotacoesTecnicas);
    }

    /**
     * Transita o atendimento de {@code AGENDADO} para {@code CONCLUIDO}, registrando
     * ou atualizando opcionalmente as anotações técnicas normalizadas. Quando o valor
     * informado é {@code null} (omitido na conclusão), eventuais anotações técnicas
     * pré-existentes são preservadas; textos vazios ou apenas espaços limpam o campo.
     * Preserva integralmente data/hora, cliente, itens, preços praticados e valor total.
     */
    public void concluir(String anotacoesTecnicas) {
        validarTransicaoPara(StatusAtendimento.CONCLUIDO);
        this.status = StatusAtendimento.CONCLUIDO;
        if (anotacoesTecnicas != null) {
            this.anotacoesTecnicas = normalizarAnotacoesTecnicas(anotacoesTecnicas);
        }
    }

    /**
     * Transita o atendimento de {@code AGENDADO} para {@code CANCELADO}, preservando
     * integralmente anotações técnicas, data/hora, cliente, itens, preços praticados e valor total.
     */
    public void cancelar() {
        validarTransicaoPara(StatusAtendimento.CANCELADO);
        this.status = StatusAtendimento.CANCELADO;
    }

    private static String normalizarAnotacoesTecnicas(String anotacoesTecnicas) {
        if (anotacoesTecnicas != null && !anotacoesTecnicas.isBlank()) {
            return anotacoesTecnicas.trim();
        }
        return null;
    }

    private void validarTransicaoPara(StatusAtendimento destino) {
        if (this.status == null || !this.status.podeTransitarPara(destino)) {
            throw new InvalidAtendimentoStatusTransitionException(this.status, destino);
        }
    }

    @PrePersist
    void prePersist() {
        if (this.status == null) {
            this.status = StatusAtendimento.AGENDADO;
        }
        if (this.valorTotal == null) {
            this.valorTotal = new BigDecimal("0.00");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Atendimento other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
