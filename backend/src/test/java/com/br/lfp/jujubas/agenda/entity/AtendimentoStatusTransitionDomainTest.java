package com.br.lfp.jujubas.agenda.entity;

import com.br.lfp.jujubas.agenda.exception.InvalidAtendimentoStatusTransitionException;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Testes unitários puros de domínio (agenda/entity) para a máquina de estados
 * de {@link StatusAtendimento} e transições de {@link Atendimento} (card [S3-03]).
 */
class AtendimentoStatusTransitionDomainTest {

    private Usuario cabeleireira;
    private Cliente cliente;
    private Servico corte;
    private Servico coloracao;
    private LocalDateTime dataHora;

    @BeforeEach
    void setUp() {
        cabeleireira = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        cliente = Cliente.builder()
                .id(10L)
                .usuario(cabeleireira)
                .nome("Maria Silva")
                .telefone("(11) 99999-8888")
                .ativo(Boolean.TRUE)
                .build();
        corte = Servico.builder()
                .id(20L)
                .usuario(cabeleireira)
                .categoria("Corte")
                .nomeVariacao("Feminino")
                .precoPadrao(new BigDecimal("80.00"))
                .ativo(Boolean.TRUE)
                .build();
        coloracao = Servico.builder()
                .id(21L)
                .usuario(cabeleireira)
                .categoria("Coloração")
                .nomeVariacao("Global")
                .precoPadrao(new BigDecimal("150.00"))
                .ativo(Boolean.TRUE)
                .build();
        dataHora = LocalDateTime.of(2026, 12, 23, 14, 30);
    }

    private Atendimento novoAtendimentoAgendado() {
        Atendimento atendimento = Atendimento.builder()
                .id(100L)
                .usuario(cabeleireira)
                .cliente(cliente)
                .dataHora(dataHora)
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("0.00"))
                .build();
        atendimento.adicionarItem(ItemAtendimento.registrar(corte, new BigDecimal("80.00")));
        atendimento.adicionarItem(ItemAtendimento.registrar(coloracao, new BigDecimal("140.50")));
        atendimento.recalcularValorTotal();
        return atendimento;
    }

    @Test
    void deveValidarMatrizCompletaDeTransicoesPermitidasEBloqueadasNoEnum() {
        // AGENDADO
        assertTrue(StatusAtendimento.AGENDADO.podeTransitarPara(StatusAtendimento.CONCLUIDO));
        assertTrue(StatusAtendimento.AGENDADO.podeTransitarPara(StatusAtendimento.CANCELADO));
        assertFalse(StatusAtendimento.AGENDADO.podeTransitarPara(StatusAtendimento.AGENDADO));
        assertFalse(StatusAtendimento.AGENDADO.podeTransitarPara(null));

        // CONCLUIDO (terminal)
        assertFalse(StatusAtendimento.CONCLUIDO.podeTransitarPara(StatusAtendimento.AGENDADO));
        assertFalse(StatusAtendimento.CONCLUIDO.podeTransitarPara(StatusAtendimento.CONCLUIDO));
        assertFalse(StatusAtendimento.CONCLUIDO.podeTransitarPara(StatusAtendimento.CANCELADO));
        assertFalse(StatusAtendimento.CONCLUIDO.podeTransitarPara(null));

        // CANCELADO (terminal)
        assertFalse(StatusAtendimento.CANCELADO.podeTransitarPara(StatusAtendimento.AGENDADO));
        assertFalse(StatusAtendimento.CANCELADO.podeTransitarPara(StatusAtendimento.CONCLUIDO));
        assertFalse(StatusAtendimento.CANCELADO.podeTransitarPara(StatusAtendimento.CANCELADO));
        assertFalse(StatusAtendimento.CANCELADO.podeTransitarPara(null));
    }

    @Test
    void deveConcluirAtendimentoAgendadoComAnotacoesNormalizadasEPreservarItensEValores() {
        Atendimento atendimento = novoAtendimentoAgendado();

        atendimento.concluir("  Retoque raiz 7.1 + OX 20vol  ");

        assertEquals(StatusAtendimento.CONCLUIDO, atendimento.getStatus());
        assertEquals("Retoque raiz 7.1 + OX 20vol", atendimento.getAnotacoesTecnicas());
        assertEquals(dataHora, atendimento.getDataHora());
        assertSame(cliente, atendimento.getCliente());
        assertEquals(2, atendimento.getItens().size());
        assertEquals(new BigDecimal("80.00"), atendimento.getItens().get(0).getPrecoPraticado());
        assertEquals(new BigDecimal("140.50"), atendimento.getItens().get(1).getPrecoPraticado());
        assertEquals(new BigDecimal("220.50"), atendimento.getValorTotal());
    }

    @Test
    void deveNormalizarAnotacoesNulasVaziasOuApenasEspacosParaNullAoConcluir() {
        Atendimento a1 = novoAtendimentoAgendado();
        a1.concluir(null);
        assertEquals(StatusAtendimento.CONCLUIDO, a1.getStatus());
        assertNull(a1.getAnotacoesTecnicas());

        Atendimento a2 = novoAtendimentoAgendado();
        a2.concluir("");
        assertEquals(StatusAtendimento.CONCLUIDO, a2.getStatus());
        assertNull(a2.getAnotacoesTecnicas());

        Atendimento a3 = novoAtendimentoAgendado();
        a3.concluir("   \t\n  ");
        assertEquals(StatusAtendimento.CONCLUIDO, a3.getStatus());
        assertNull(a3.getAnotacoesTecnicas());
    }

    @Test
    void deveCancelarAtendimentoAgendadoPreservandoAnotacoesItensEValores() {
        Atendimento atendimento = novoAtendimentoAgendado();
        atendimento.setAnotacoesTecnicas("Observação pré-existente");

        atendimento.cancelar();

        assertEquals(StatusAtendimento.CANCELADO, atendimento.getStatus());
        assertEquals("Observação pré-existente", atendimento.getAnotacoesTecnicas());
        assertEquals(dataHora, atendimento.getDataHora());
        assertSame(cliente, atendimento.getCliente());
        assertEquals(2, atendimento.getItens().size());
        assertEquals(new BigDecimal("80.00"), atendimento.getItens().get(0).getPrecoPraticado());
        assertEquals(new BigDecimal("140.50"), atendimento.getItens().get(1).getPrecoPraticado());
        assertEquals(new BigDecimal("220.50"), atendimento.getValorTotal());
    }

    @Test
    void deveBloquearTodasAsTransicoesInvalidasAPartirDeConcluidoSemMutarEstado() {
        Atendimento concluido = novoAtendimentoAgendado();
        concluido.concluir("Fórmula original");

        InvalidAtendimentoStatusTransitionException exCancelar = assertThrows(
                InvalidAtendimentoStatusTransitionException.class,
                concluido::cancelar);
        assertEquals(StatusAtendimento.CONCLUIDO, exCancelar.getStatusAtual());
        assertEquals(StatusAtendimento.CANCELADO, exCancelar.getStatusDestino());

        InvalidAtendimentoStatusTransitionException exReconcluir = assertThrows(
                InvalidAtendimentoStatusTransitionException.class,
                () -> concluido.concluir("Nova fórmula indevida"));
        assertEquals(StatusAtendimento.CONCLUIDO, exReconcluir.getStatusAtual());
        assertEquals(StatusAtendimento.CONCLUIDO, exReconcluir.getStatusDestino());

        assertEquals(StatusAtendimento.CONCLUIDO, concluido.getStatus());
        assertEquals("Fórmula original", concluido.getAnotacoesTecnicas());
        assertEquals(2, concluido.getItens().size());
        assertEquals(new BigDecimal("220.50"), concluido.getValorTotal());
    }

    @Test
    void deveBloquearTodasAsTransicoesInvalidasAPartirDeCanceladoSemMutarEstado() {
        Atendimento cancelado = novoAtendimentoAgendado();
        cancelado.cancelar();

        InvalidAtendimentoStatusTransitionException exConcluir = assertThrows(
                InvalidAtendimentoStatusTransitionException.class,
                () -> cancelado.concluir("Anotação indevida"));
        assertEquals(StatusAtendimento.CANCELADO, exConcluir.getStatusAtual());
        assertEquals(StatusAtendimento.CONCLUIDO, exConcluir.getStatusDestino());

        InvalidAtendimentoStatusTransitionException exRecancelar = assertThrows(
                InvalidAtendimentoStatusTransitionException.class,
                cancelado::cancelar);
        assertEquals(StatusAtendimento.CANCELADO, exRecancelar.getStatusAtual());
        assertEquals(StatusAtendimento.CANCELADO, exRecancelar.getStatusDestino());

        assertEquals(StatusAtendimento.CANCELADO, cancelado.getStatus());
        assertNull(cancelado.getAnotacoesTecnicas());
        assertEquals(2, cancelado.getItens().size());
        assertEquals(new BigDecimal("220.50"), cancelado.getValorTotal());
    }

    @Test
    void deveLancarExcecaoDeTransicaoInvalidaQuandoStatusForNulo() {
        Atendimento semStatus = novoAtendimentoAgendado();
        semStatus.setStatus(null);

        assertThrows(InvalidAtendimentoStatusTransitionException.class, () -> semStatus.concluir("nota"));
        assertThrows(InvalidAtendimentoStatusTransitionException.class, semStatus::cancelar);
    }
}
