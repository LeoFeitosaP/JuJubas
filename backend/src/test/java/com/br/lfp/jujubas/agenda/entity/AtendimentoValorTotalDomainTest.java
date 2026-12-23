package com.br.lfp.jujubas.agenda.entity;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Testes unitários puros de domínio (agenda/entity) para fotografia de
 * precoPraticado e cálculo exato de valorTotal (card [S3-02]).
 */
class AtendimentoValorTotalDomainTest {

    private Servico servicoCorte;

    @BeforeEach
    void setUp() {
        Usuario cabeleireira = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        servicoCorte = Servico.builder()
                .id(20L)
                .usuario(cabeleireira)
                .categoria("Corte")
                .nomeVariacao("Feminino")
                .precoPadrao(new BigDecimal("80.0"))
                .ativo(Boolean.TRUE)
                .build();
    }

    @Test
    void deveCopiarPrecoPadraoVigenteNormalizadoEmEscalaDoisQuandoPrecoInformadoForNulo() {
        ItemAtendimento item = ItemAtendimento.registrar(servicoCorte, null);

        assertSame(servicoCorte, item.getServico());
        assertNull(item.getAtendimento());
        assertEquals(new BigDecimal("80.00"), item.getPrecoPraticado());
        assertEquals(2, item.getPrecoPraticado().scale());
    }

    @Test
    void deveGravarPrecoEspecificoOuCortesiaZeroSemAlterarPrecoPadraoDoServico() {
        ItemAtendimento itemComDesconto = ItemAtendimento.registrar(servicoCorte, new BigDecimal("65"));
        ItemAtendimento itemCortesia = ItemAtendimento.registrar(servicoCorte, BigDecimal.ZERO);

        assertEquals(new BigDecimal("65.00"), itemComDesconto.getPrecoPraticado());
        assertEquals(new BigDecimal("0.00"), itemCortesia.getPrecoPraticado());
        assertEquals(new BigDecimal("80.0"), servicoCorte.getPrecoPadrao());
    }

    @Test
    void deveManterPrecoPraticadoImutavelAposReajusteOuInativacaoDoServicoNoCatalogo() {
        ItemAtendimento itemPadrao = ItemAtendimento.registrar(servicoCorte, null);
        ItemAtendimento itemAjustado = ItemAtendimento.registrar(servicoCorte, new BigDecimal("70.00"));

        servicoCorte.setPrecoPadrao(new BigDecimal("110.00"));
        servicoCorte.setNomeVariacao("Feminino Reajustado");
        servicoCorte.inativar();

        assertEquals(new BigDecimal("80.00"), itemPadrao.getPrecoPraticado());
        assertEquals(new BigDecimal("70.00"), itemAjustado.getPrecoPraticado());
    }

    @Test
    void deveRejeitarServicoNuloPrecoNegativoOuComMaisDeDuasCasasDecimaisEmRegistrar() {
        assertThrows(NullPointerException.class, () -> ItemAtendimento.registrar(null, new BigDecimal("50.00")));
        assertThrows(IllegalArgumentException.class,
                () -> ItemAtendimento.registrar(servicoCorte, new BigDecimal("-0.01")));
        assertThrows(ArithmeticException.class,
                () -> ItemAtendimento.registrar(servicoCorte, new BigDecimal("10.555")));
    }

    @Test
    void deveRecalcularValorTotalComoSomaExataDosItensComCentavosSemArredondamentoIntermediario() {
        Atendimento atendimento = Atendimento.builder()
                .valorTotal(new BigDecimal("999.99"))
                .build();

        atendimento.adicionarItem(ItemAtendimento.registrar(servicoCorte, new BigDecimal("45.50")));
        atendimento.adicionarItem(ItemAtendimento.registrar(servicoCorte, new BigDecimal("120.00")));
        atendimento.adicionarItem(ItemAtendimento.registrar(servicoCorte, new BigDecimal("60.25")));

        BigDecimal calculado = atendimento.recalcularValorTotal();

        assertEquals(new BigDecimal("225.75"), calculado);
        assertEquals(new BigDecimal("225.75"), atendimento.getValorTotal());
        assertEquals(2, atendimento.getValorTotal().scale());
    }

    @Test
    void deveRecalcularValorTotalZeroParaItensDeCortesiaOuListaVaziaEAposRemocaoDeItem() {
        Atendimento vazio = Atendimento.builder()
                .valorTotal(new BigDecimal("50.00"))
                .build();
        assertEquals(new BigDecimal("0.00"), vazio.recalcularValorTotal());
        assertEquals(new BigDecimal("0.00"), vazio.getValorTotal());

        Atendimento cortesia = Atendimento.builder().build();
        ItemAtendimento itemZero1 = ItemAtendimento.registrar(servicoCorte, BigDecimal.ZERO);
        ItemAtendimento itemZero2 = ItemAtendimento.registrar(servicoCorte, new BigDecimal("0.00"));
        cortesia.adicionarItem(itemZero1);
        cortesia.adicionarItem(itemZero2);

        assertEquals(new BigDecimal("0.00"), cortesia.recalcularValorTotal());
        assertEquals(new BigDecimal("0.00"), cortesia.getValorTotal());

        ItemAtendimento itemPago = ItemAtendimento.registrar(servicoCorte, new BigDecimal("80.00"));
        cortesia.adicionarItem(itemPago);
        assertEquals(new BigDecimal("80.00"), cortesia.recalcularValorTotal());

        cortesia.removerItem(itemPago);
        assertEquals(new BigDecimal("0.00"), cortesia.recalcularValorTotal());
    }
}
