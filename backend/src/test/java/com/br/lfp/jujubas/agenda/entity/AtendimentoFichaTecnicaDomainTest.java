package com.br.lfp.jujubas.agenda.entity;

import com.br.lfp.jujubas.agenda.dto.HistoricoAtendimentoClienteResponse;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Testes unitários puros de domínio (agenda/entity) para ficha técnica
 * ({@link Atendimento#atualizarAnotacoesTecnicas(String)}, compatibilidade de
 * {@link Atendimento#concluir(String)} e mapeamento determinístico de
 * {@link HistoricoAtendimentoClienteResponse}) (card [S3-04]).
 */
class AtendimentoFichaTecnicaDomainTest {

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
                .nomeVariacao("Retoque de Raiz")
                .precoPadrao(new BigDecimal("180.00"))
                .ativo(Boolean.TRUE)
                .build();
        dataHora = LocalDateTime.of(2026, 12, 23, 14, 30);
    }

    private Atendimento novoAtendimento(StatusAtendimento status, String anotacoes) {
        Atendimento atendimento = Atendimento.builder()
                .id(100L)
                .usuario(cabeleireira)
                .cliente(cliente)
                .dataHora(dataHora)
                .status(status)
                .anotacoesTecnicas(anotacoes)
                .valorTotal(new BigDecimal("0.00"))
                .build();
        ItemAtendimento i1 = ItemAtendimento.registrar(corte, new BigDecimal("80.00"));
        i1.setId(501L);
        ItemAtendimento i2 = ItemAtendimento.registrar(coloracao, new BigDecimal("165.50"));
        i2.setId(502L);
        atendimento.adicionarItem(i1);
        atendimento.adicionarItem(i2);
        atendimento.recalcularValorTotal();
        return atendimento;
    }

    @Test
    void deveRegistrarEAtualizarAnotacoesComTrimEPreservarTodosOsDemaisCampos() {
        Atendimento atendimento = novoAtendimento(StatusAtendimento.AGENDADO, null);

        atendimento.atualizarAnotacoesTecnicas("  7.1 (30g) + OX 20vol (1:1.5)  ");

        assertEquals("7.1 (30g) + OX 20vol (1:1.5)", atendimento.getAnotacoesTecnicas());
        assertEquals(StatusAtendimento.AGENDADO, atendimento.getStatus());
        assertEquals(dataHora, atendimento.getDataHora());
        assertSame(cliente, atendimento.getCliente());
        assertEquals(2, atendimento.getItens().size());
        assertEquals(new BigDecimal("80.00"), atendimento.getItens().get(0).getPrecoPraticado());
        assertEquals(new BigDecimal("165.50"), atendimento.getItens().get(1).getPrecoPraticado());
        assertEquals(new BigDecimal("245.50"), atendimento.getValorTotal());
    }

    @Test
    void deveSuportarTextoLongoMultilinhaComAcentosProporcoesECaracteresEspeciais() {
        String bloco = "Raiz: 7.1 (30g) + 7.0 (15g) + OX 20vol (1:1.5)\n"
                + "Comprimento: tonalizante 8.1 c/ OX 10vol — pausa 35 min!\n"
                + "Obs.: excelente cobertura de brancos (100%), hidratar c/ máscara ácida.\n";
        String textoLongo = bloco.repeat(20).trim();
        Atendimento atendimento = novoAtendimento(StatusAtendimento.CONCLUIDO, "Fórmula anterior");

        atendimento.atualizarAnotacoesTecnicas("  \n" + textoLongo + "\n  ");

        assertEquals(textoLongo, atendimento.getAnotacoesTecnicas());
        assertEquals(StatusAtendimento.CONCLUIDO, atendimento.getStatus());
        assertEquals(new BigDecimal("245.50"), atendimento.getValorTotal());
        assertEquals(2, atendimento.getItens().size());
    }

    @Test
    void devePermitirEdicaoEmQualquerStatusELimparQuandoNuloVazioOuEspacos() {
        for (StatusAtendimento status : StatusAtendimento.values()) {
            Atendimento a = novoAtendimento(status, "Anotação inicial");
            a.atualizarAnotacoesTecnicas("  Nova fórmula  ");
            assertEquals("Nova fórmula", a.getAnotacoesTecnicas());
            assertEquals(status, a.getStatus());
            assertEquals(new BigDecimal("245.50"), a.getValorTotal());

            a.atualizarAnotacoesTecnicas(null);
            assertNull(a.getAnotacoesTecnicas());
            assertEquals(status, a.getStatus());

            a.atualizarAnotacoesTecnicas("Recarregada");
            a.atualizarAnotacoesTecnicas("");
            assertNull(a.getAnotacoesTecnicas());

            a.atualizarAnotacoesTecnicas("Recarregada novamente");
            a.atualizarAnotacoesTecnicas("   \t\n  ");
            assertNull(a.getAnotacoesTecnicas());
            assertEquals(2, a.getItens().size());
        }
    }

    @Test
    void devePreservarAnotacoesPreExistentesAoConcluirComNullESobrescreverOuLimparQuandoInformado() {
        Atendimento comNotaOmitida = novoAtendimento(StatusAtendimento.AGENDADO, "Fórmula pré-salva");
        comNotaOmitida.concluir(null);
        assertEquals(StatusAtendimento.CONCLUIDO, comNotaOmitida.getStatus());
        assertEquals("Fórmula pré-salva", comNotaOmitida.getAnotacoesTecnicas());

        Atendimento comNotaAtualizada = novoAtendimento(StatusAtendimento.AGENDADO, "Fórmula pré-salva");
        comNotaAtualizada.concluir("  Fórmula final 8.0  ");
        assertEquals(StatusAtendimento.CONCLUIDO, comNotaAtualizada.getStatus());
        assertEquals("Fórmula final 8.0", comNotaAtualizada.getAnotacoesTecnicas());

        Atendimento comNotaLimpa = novoAtendimento(StatusAtendimento.AGENDADO, "Fórmula pré-salva");
        comNotaLimpa.concluir("   ");
        assertEquals(StatusAtendimento.CONCLUIDO, comNotaLimpa.getStatus());
        assertNull(comNotaLimpa.getAnotacoesTecnicas());
    }

    @Test
    void deveMapearHistoricoAtendimentoClienteResponseComItensOrdenadosPorIdAscNullsLast() {
        Atendimento atendimento = Atendimento.builder()
                .id(105L)
                .usuario(cabeleireira)
                .cliente(cliente)
                .dataHora(dataHora)
                .status(StatusAtendimento.CONCLUIDO)
                .anotacoesTecnicas("Fórmula 7.1")
                .valorTotal(new BigDecimal("245.50"))
                .build();

        ItemAtendimento itemSemId = ItemAtendimento.registrar(corte, new BigDecimal("10.00"));
        ItemAtendimento itemMaior = ItemAtendimento.registrar(coloracao, new BigDecimal("165.50"));
        itemMaior.setId(602L);
        ItemAtendimento itemMenor = ItemAtendimento.registrar(corte, new BigDecimal("70.00"));
        itemMenor.setId(601L);

        atendimento.adicionarItem(itemSemId);
        atendimento.adicionarItem(itemMaior);
        atendimento.adicionarItem(itemMenor);

        HistoricoAtendimentoClienteResponse dto = HistoricoAtendimentoClienteResponse.from(atendimento);

        assertEquals(105L, dto.id());
        assertEquals(dataHora, dto.dataHora());
        assertEquals(StatusAtendimento.CONCLUIDO, dto.status());
        assertEquals(new BigDecimal("245.50"), dto.valorTotal());
        assertEquals("Fórmula 7.1", dto.anotacoesTecnicas());
        assertEquals(3, dto.itens().size());
        assertEquals(601L, dto.itens().get(0).id());
        assertEquals("Corte", dto.itens().get(0).categoria());
        assertEquals("Feminino", dto.itens().get(0).nomeVariacao());
        assertEquals(new BigDecimal("70.00"), dto.itens().get(0).precoPraticado());
        assertEquals(602L, dto.itens().get(1).id());
        assertEquals("Coloração", dto.itens().get(1).categoria());
        assertEquals("Retoque de Raiz", dto.itens().get(1).nomeVariacao());
        assertEquals(new BigDecimal("165.50"), dto.itens().get(1).precoPraticado());
        assertNull(dto.itens().get(2).id());
    }
}
