package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.AtualizarAnotacoesTecnicasRequest;
import com.br.lfp.jujubas.agenda.dto.ConcluirAtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.HistoricoAtendimentoClienteResponse;
import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Testes unitários espelhados do módulo agenda/service para o card [S3-04]:
 * edição de ficha técnica, compatibilidade com conclusão, histórico por cliente,
 * filtros opcionais, defesa em profundidade e isolamento anti-enumeração.
 */
@ExtendWith(MockitoExtension.class)
class AtendimentoFichaTecnicaServiceTest {

    @Mock
    private AtendimentoRepository atendimentoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ServicoRepository servicoRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private AtendimentoService atendimentoService;

    private Usuario cabeleireiraA;
    private Cliente clienteA;
    private Servico corteA;
    private Servico coloracaoA;

    @BeforeEach
    void setUp() {
        DomainOwnershipGuard domainOwnershipGuard = new DomainOwnershipGuard(authenticatedUserProvider);
        atendimentoService = new AtendimentoService(
                atendimentoRepository,
                clienteRepository,
                servicoRepository,
                authenticatedUserProvider,
                domainOwnershipGuard);

        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        clienteA = Cliente.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .nome("Maria Silva")
                .telefone("(11) 99999-8888")
                .ativo(Boolean.TRUE)
                .build();
        corteA = Servico.builder()
                .id(20L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Feminino")
                .precoPadrao(new BigDecimal("80.00"))
                .ativo(Boolean.TRUE)
                .build();
        coloracaoA = Servico.builder()
                .id(21L)
                .usuario(cabeleireiraA)
                .categoria("Coloração")
                .nomeVariacao("Retoque de Raiz")
                .precoPadrao(new BigDecimal("180.00"))
                .ativo(Boolean.TRUE)
                .build();
    }

    private Atendimento novoAtendimento(Long id, LocalDateTime dataHora, StatusAtendimento status, String anotacoes) {
        Atendimento atendimento = Atendimento.builder()
                .id(id)
                .usuario(cabeleireiraA)
                .cliente(clienteA)
                .dataHora(dataHora)
                .status(status)
                .anotacoesTecnicas(anotacoes)
                .valorTotal(new BigDecimal("0.00"))
                .build();
        ItemAtendimento i1 = ItemAtendimento.registrar(corteA, new BigDecimal("80.00"));
        i1.setId(501L);
        ItemAtendimento i2 = ItemAtendimento.registrar(coloracaoA, new BigDecimal("165.50"));
        i2.setId(502L);
        atendimento.adicionarItem(i1);
        atendimento.adicionarItem(i2);
        atendimento.recalcularValorTotal();
        return atendimento;
    }

    @Test
    void deveDeclararTransacoesCorretasEmAtualizarAnotacoesEListarHistorico() throws NoSuchMethodException {
        Method atualizar = AtendimentoService.class.getMethod(
                "atualizarAnotacoesTecnicas", Long.class, AtualizarAnotacoesTecnicasRequest.class);
        Transactional txAtualizar = atualizar.getAnnotation(Transactional.class);
        assertNotNull(txAtualizar);
        assertFalse(txAtualizar.readOnly());

        Method listarHistorico = AtendimentoService.class.getMethod(
                "listarHistoricoPorCliente", Long.class, StatusAtendimento.class, Boolean.class);
        Transactional txListar = listarHistorico.getAnnotation(Transactional.class);
        assertNotNull(txListar);
        assertTrue(txListar.readOnly());
    }

    @Test
    void deveSalvarEditarELimparAnotacoesTecnicasPreservandoItensValoresEStatus() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        Atendimento atendimento = novoAtendimento(
                100L, LocalDateTime.of(2026, 12, 23, 14, 0), StatusAtendimento.CONCLUIDO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(100L, 1L)).thenReturn(Optional.of(atendimento));

        AtendimentoResponse salvo = atendimentoService.atualizarAnotacoesTecnicas(
                100L, new AtualizarAnotacoesTecnicasRequest("  Fórmula 7.1 + OX 20vol  "));
        assertEquals("Fórmula 7.1 + OX 20vol", salvo.anotacoesTecnicas());
        assertEquals(StatusAtendimento.CONCLUIDO, salvo.status());
        assertEquals(new BigDecimal("245.50"), salvo.valorTotal());
        assertEquals(2, salvo.itens().size());
        assertEquals(new BigDecimal("80.00"), salvo.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("165.50"), salvo.itens().get(1).precoPraticado());

        AtendimentoResponse limpo = atendimentoService.atualizarAnotacoesTecnicas(
                100L, new AtualizarAnotacoesTecnicasRequest("   "));
        assertNull(limpo.anotacoesTecnicas());
        assertEquals(StatusAtendimento.CONCLUIDO, limpo.status());
        assertEquals(new BigDecimal("245.50"), limpo.valorTotal());

        verify(atendimentoRepository, times(2)).save(atendimento);
    }

    @Test
    void devePreservarAnotacoesPreExistentesAoConcluirSemInformarNovoTexto() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        Atendimento a1 = novoAtendimento(
                101L, LocalDateTime.of(2026, 12, 23, 15, 0), StatusAtendimento.AGENDADO, "Fórmula prévia");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(101L, 1L)).thenReturn(Optional.of(a1));

        AtendimentoResponse r1 = atendimentoService.concluir(101L, null);
        assertEquals(StatusAtendimento.CONCLUIDO, r1.status());
        assertEquals("Fórmula prévia", r1.anotacoesTecnicas());

        Atendimento a2 = novoAtendimento(
                102L, LocalDateTime.of(2026, 12, 23, 16, 0), StatusAtendimento.AGENDADO, "Outra fórmula prévia");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(102L, 1L)).thenReturn(Optional.of(a2));

        AtendimentoResponse r2 = atendimentoService.concluir(102L, new ConcluirAtendimentoRequest(null));
        assertEquals(StatusAtendimento.CONCLUIDO, r2.status());
        assertEquals("Outra fórmula prévia", r2.anotacoesTecnicas());
    }

    @Test
    void deveRetornarHistoricoDecrescenteEListaVaziaEPreservarHistoricoDeClienteEServicosInativos() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(clienteA));

        // Cliente sem atendimentos -> []
        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of());
        List<HistoricoAtendimentoClienteResponse> vazio =
                atendimentoService.listarHistoricoPorCliente(10L, null, null);
        assertTrue(vazio.isEmpty());

        // Cliente inativada e serviços inativados/reajustados após atendimento
        Atendimento maisRecente = novoAtendimento(
                202L, LocalDateTime.of(2026, 12, 20, 14, 0), StatusAtendimento.CONCLUIDO, "Retoque 7.1");
        Atendimento maisAntigo = novoAtendimento(
                201L, LocalDateTime.of(2026, 10, 10, 10, 0), StatusAtendimento.CONCLUIDO, "Primeira 7.0");
        clienteA.inativar();
        corteA.inativar();
        corteA.setPrecoPadrao(new BigDecimal("199.00"));
        coloracaoA.inativar();
        coloracaoA.setPrecoPadrao(new BigDecimal("350.00"));

        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of(maisRecente, maisAntigo));

        List<HistoricoAtendimentoClienteResponse> historico =
                atendimentoService.listarHistoricoPorCliente(10L, null, Boolean.FALSE);

        assertEquals(2, historico.size());
        assertEquals(202L, historico.get(0).id());
        assertEquals("Retoque 7.1", historico.get(0).anotacoesTecnicas());
        assertEquals(new BigDecimal("80.00"), historico.get(0).itens().get(0).precoPraticado());
        assertEquals("Corte", historico.get(0).itens().get(0).categoria());
        assertEquals("Feminino", historico.get(0).itens().get(0).nomeVariacao());
        assertEquals(new BigDecimal("165.50"), historico.get(0).itens().get(1).precoPraticado());
        assertEquals(201L, historico.get(1).id());
    }

    @Test
    void deveDespacharAsQuatroQueriesConsolidadasConformeFiltros() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of());
        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO)).thenReturn(List.of());
        when(atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of());
        when(atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO)).thenReturn(List.of());

        atendimentoService.listarHistoricoPorCliente(10L, null, null);
        atendimentoService.listarHistoricoPorCliente(10L, StatusAtendimento.CONCLUIDO, null);
        atendimentoService.listarHistoricoPorCliente(10L, null, Boolean.TRUE);
        atendimentoService.listarHistoricoPorCliente(10L, StatusAtendimento.CONCLUIDO, Boolean.TRUE);

        verify(atendimentoRepository).findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L);
        verify(atendimentoRepository).findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO);
        verify(atendimentoRepository).findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(10L, 1L);
        verify(atendimentoRepository).findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO);
    }

    @Test
    void deveImpedirAcessoCruzadoEInexistenteCom404EDefesaEmProfundidade() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        when(clienteRepository.findByIdAndUsuarioId(888L, 1L)).thenReturn(Optional.empty());

        assertThrows(DomainResourceNotFoundException.class,
                () -> atendimentoService.atualizarAnotacoesTecnicas(
                        999L, new AtualizarAnotacoesTecnicasRequest("nota indevida")));
        verify(atendimentoRepository, never()).save(any());

        assertThrows(DomainResourceNotFoundException.class,
                () -> atendimentoService.listarHistoricoPorCliente(888L, null, null));
        verify(clienteRepository).findByIdAndUsuarioId(888L, 1L);
        verify(atendimentoRepository, never()).findHistoricoWithItensByClienteIdAndUsuarioId(any(), any());
        verify(atendimentoRepository, never()).findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
                any(), any(), any());
        verify(atendimentoRepository, never()).findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(
                any(), any());
        verify(atendimentoRepository, never()).findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
                any(), any(), any());
    }

    @Test
    void deveBloquearSemInteragirComAtendimentoRepositoryQuandoClienteForDeOutraCabeleireira() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findByIdAndUsuarioId(777L, 1L)).thenReturn(Optional.empty());

        assertThrows(DomainResourceNotFoundException.class,
                () -> atendimentoService.listarHistoricoPorCliente(777L, StatusAtendimento.CONCLUIDO, Boolean.TRUE));
        verifyNoInteractions(atendimentoRepository);
    }
}
