package com.br.lfp.jujubas.agenda;

import com.br.lfp.jujubas.agenda.dto.AtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.ItemAtendimentoRequest;
import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.exception.InvalidAgendaFilterException;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.service.AtendimentoService;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AtendimentoServiceTest {

    @Mock
    private AtendimentoRepository atendimentoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ServicoRepository servicoRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private AtendimentoService atendimentoService;

    private Usuario cabeleireira;
    private Cliente clienteAtiva;
    private Servico corte;
    private Servico coloracao;

    @BeforeEach
    void setUp() {
        DomainOwnershipGuard domainOwnershipGuard = new DomainOwnershipGuard(authenticatedUserProvider);
        atendimentoService = new AtendimentoService(
                atendimentoRepository,
                clienteRepository,
                servicoRepository,
                authenticatedUserProvider,
                domainOwnershipGuard);

        cabeleireira = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
        clienteAtiva = Cliente.builder()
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
                .nomeVariacao("Com Tratamento")
                .precoPadrao(new BigDecimal("120"))
                .ativo(Boolean.TRUE)
                .build();
        coloracao = Servico.builder()
                .id(21L)
                .usuario(cabeleireira)
                .categoria("Coloração")
                .nomeVariacao("Retoque de Raiz")
                .precoPadrao(new BigDecimal("180.5"))
                .ativo(Boolean.TRUE)
                .build();
    }

    @Test
    void deveCriarAtendimentoComMultiplosServicosStatusAgendadoESomaExata() {
        LocalDateTime dataHora = LocalDateTime.of(2026, 12, 22, 14, 0);
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(100L);
            long itemId = 500L;
            for (ItemAtendimento item : a.getItens()) {
                item.setId(itemId++);
            }
            return a;
        });

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                dataHora,
                List.of(new ItemAtendimentoRequest(20L), new ItemAtendimentoRequest(21L)));

        AtendimentoResponse response = atendimentoService.criar(request);

        ArgumentCaptor<Atendimento> captor = ArgumentCaptor.forClass(Atendimento.class);
        verify(atendimentoRepository).save(captor.capture());
        Atendimento persistido = captor.getValue();

        assertSame(cabeleireira, persistido.getUsuario());
        assertSame(clienteAtiva, persistido.getCliente());
        assertEquals(dataHora, persistido.getDataHora());
        assertEquals(StatusAtendimento.AGENDADO, persistido.getStatus());
        assertEquals(new BigDecimal("300.50"), persistido.getValorTotal());
        assertEquals(2, persistido.getItens().size());
        assertEquals(new BigDecimal("120.00"), persistido.getItens().get(0).getPrecoPraticado());
        assertEquals(new BigDecimal("180.50"), persistido.getItens().get(1).getPrecoPraticado());

        assertEquals(100L, response.id());
        assertEquals(StatusAtendimento.AGENDADO, response.status());
        assertEquals(new BigDecimal("300.50"), response.valorTotal());
        assertNull(response.anotacoesTecnicas());
        assertEquals(10L, response.cliente().id());
        assertEquals("Maria Silva", response.cliente().nome());
        assertEquals("(11) 99999-8888", response.cliente().telefone());
        assertEquals(2, response.itens().size());
        assertEquals(20L, response.itens().get(0).servicoId());
        assertEquals("Corte", response.itens().get(0).categoria());
        assertEquals("Com Tratamento", response.itens().get(0).nomeVariacao());
    }

    @Test
    void deveCriarAtendimentoComServicoUnicoPrecoZeroEServicoRepetidoComCache() {
        Servico avaliacao = Servico.builder()
                .id(22L)
                .usuario(cabeleireira)
                .categoria("Avaliação")
                .nomeVariacao("Teste de Mecha")
                .precoPadrao(BigDecimal.ZERO)
                .ativo(Boolean.TRUE)
                .build();
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(avaliacao));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(101L);
            return a;
        });

        AtendimentoRequest requestUnico = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 22, 10, 0),
                List.of(new ItemAtendimentoRequest(22L)));
        AtendimentoResponse unico = atendimentoService.criar(requestUnico);
        assertEquals(new BigDecimal("0.00"), unico.valorTotal());
        assertEquals(1, unico.itens().size());
        assertEquals(new BigDecimal("0.00"), unico.itens().get(0).precoPraticado());

        AtendimentoRequest requestRepetido = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 22, 11, 0),
                List.of(new ItemAtendimentoRequest(20L), new ItemAtendimentoRequest(20L)));
        AtendimentoResponse repetido = atendimentoService.criar(requestRepetido);
        assertEquals(2, repetido.itens().size());
        assertEquals(new BigDecimal("240.00"), repetido.valorTotal());
        verify(servicoRepository, times(1)).findByIdAndUsuarioIdAndAtivoTrue(20L, 1L);
    }

    @Test
    void deveRecusarCriacaoSemPersistenciaParcialQuandoClienteOuServicoIndisponivel() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);

        // Cliente inexistente, inativa ou de outra profissional
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(99L, 1L)).thenReturn(Optional.empty());
        AtendimentoRequest reqClienteInvalida = new AtendimentoRequest(
                99L,
                LocalDateTime.of(2026, 12, 22, 14, 0),
                List.of(new ItemAtendimentoRequest(20L)));
        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.criar(reqClienteInvalida));
        verify(servicoRepository, never()).findByIdAndUsuarioIdAndAtivoTrue(any(), any());
        verify(atendimentoRepository, never()).save(any());

        // Mistura de serviço válido próprio com serviço indisponível/alheio
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(999L, 1L)).thenReturn(Optional.empty());
        AtendimentoRequest reqServicoMisto = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 22, 15, 0),
                List.of(new ItemAtendimentoRequest(20L), new ItemAtendimentoRequest(999L)));
        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.criar(reqServicoMisto));
        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveListarGeralPorDataEPorPeriodoComIntervaloSemiabertoEListaVazia() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        Atendimento manha = Atendimento.builder()
                .id(1L)
                .usuario(cabeleireira)
                .cliente(clienteAtiva)
                .dataHora(LocalDateTime.of(2026, 12, 22, 0, 0, 0))
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("120.00"))
                .build();
        Atendimento noite = Atendimento.builder()
                .id(2L)
                .usuario(cabeleireira)
                .cliente(clienteAtiva)
                .dataHora(LocalDateTime.of(2026, 12, 22, 23, 59, 59))
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("180.50"))
                .build();

        LocalDate dia = LocalDate.of(2026, 12, 22);
        LocalDate fimSemana = LocalDate.of(2026, 12, 27);

        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(1L))
                .thenReturn(List.of(manha, noite));
        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                1L, LocalDateTime.of(2026, 12, 22, 0, 0), LocalDateTime.of(2026, 12, 23, 0, 0)))
                .thenReturn(List.of(manha, noite));
        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                1L, LocalDateTime.of(2026, 12, 22, 0, 0), LocalDateTime.of(2026, 12, 28, 0, 0)))
                .thenReturn(List.of(manha, noite));
        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                1L, LocalDateTime.of(2026, 12, 30, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0)))
                .thenReturn(List.of());

        assertEquals(2, atendimentoService.listar(null, null, null).size());
        assertEquals(2, atendimentoService.listar(dia, null, null).size());
        assertEquals(2, atendimentoService.listar(null, dia, dia).size());
        assertEquals(2, atendimentoService.listar(null, dia, fimSemana).size());
        assertTrue(atendimentoService.listar(LocalDate.of(2026, 12, 30), null, null).isEmpty());

        verify(atendimentoRepository).findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(1L);
        verify(atendimentoRepository, times(2)).findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                1L, LocalDateTime.of(2026, 12, 22, 0, 0), LocalDateTime.of(2026, 12, 23, 0, 0));
        verify(atendimentoRepository).findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                1L, LocalDateTime.of(2026, 12, 22, 0, 0), LocalDateTime.of(2026, 12, 28, 0, 0));
    }

    @Test
    void deveRejeitarFiltrosDePeriodoInconsistentesOuConflitantes() {
        LocalDate d1 = LocalDate.of(2026, 12, 22);
        LocalDate d2 = LocalDate.of(2026, 12, 25);

        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(null, d2, d1));
        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(null, d1, null));
        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(null, null, d2));
        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(d1, d1, null));
        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(d1, null, d2));
        assertThrows(InvalidAgendaFilterException.class, () -> atendimentoService.listar(d1, d1, d2));

        verifyNoInteractions(atendimentoRepository);
    }

    @Test
    void deveDetalharAtendimentoHistoricoComClienteEServicoInativadosEReajustePosterior() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        Cliente clienteInativada = Cliente.builder()
                .id(10L)
                .usuario(cabeleireira)
                .nome("Maria Silva")
                .telefone("(11) 99999-8888")
                .ativo(Boolean.FALSE)
                .build();
        Servico servicoReajustadoEInativo = Servico.builder()
                .id(20L)
                .usuario(cabeleireira)
                .categoria("Corte")
                .nomeVariacao("Com Tratamento")
                .precoPadrao(new BigDecimal("250.00"))
                .ativo(Boolean.FALSE)
                .build();

        Atendimento atendimento = Atendimento.builder()
                .id(70L)
                .usuario(cabeleireira)
                .cliente(clienteInativada)
                .dataHora(LocalDateTime.of(2026, 12, 10, 9, 0))
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("120.00"))
                .build();
        ItemAtendimento item = ItemAtendimento.builder()
                .id(700L)
                .servico(servicoReajustadoEInativo)
                .precoPraticado(new BigDecimal("120.00"))
                .build();
        atendimento.adicionarItem(item);

        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(70L, 1L))
                .thenReturn(Optional.of(atendimento));
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(999L, 1L))
                .thenReturn(Optional.empty());

        AtendimentoResponse detalhe = atendimentoService.buscarPorId(70L);
        assertEquals(70L, detalhe.id());
        assertEquals("Maria Silva", detalhe.cliente().nome());
        assertEquals(new BigDecimal("120.00"), detalhe.valorTotal());
        assertEquals(new BigDecimal("120.00"), detalhe.itens().get(0).precoPraticado());

        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.buscarPorId(999L));
    }
}
