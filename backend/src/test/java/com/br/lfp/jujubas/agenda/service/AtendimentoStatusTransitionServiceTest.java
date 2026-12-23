package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.ConcluirAtendimentoRequest;
import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.exception.InvalidAtendimentoStatusTransitionException;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários espelhados do módulo agenda/service para o card [S3-03]:
 * transições de status, @Transactional, preservação de histórico e isolamento anti-enumeração.
 */
@ExtendWith(MockitoExtension.class)
class AtendimentoStatusTransitionServiceTest {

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
                .nomeVariacao("Global")
                .precoPadrao(new BigDecimal("150.00"))
                .ativo(Boolean.TRUE)
                .build();
    }

    private Atendimento atendimentoComDoisItens(Long id, StatusAtendimento status) {
        Atendimento atendimento = Atendimento.builder()
                .id(id)
                .usuario(cabeleireiraA)
                .cliente(clienteA)
                .dataHora(LocalDateTime.of(2026, 12, 23, 15, 0))
                .status(status)
                .valorTotal(new BigDecimal("0.00"))
                .build();
        ItemAtendimento i1 = ItemAtendimento.registrar(corteA, new BigDecimal("80.00"));
        i1.setId(501L);
        ItemAtendimento i2 = ItemAtendimento.registrar(coloracaoA, new BigDecimal("135.25"));
        i2.setId(502L);
        atendimento.adicionarItem(i1);
        atendimento.adicionarItem(i2);
        atendimento.recalcularValorTotal();
        return atendimento;
    }

    @Test
    void deveDeclararTransacaoDeEscritaEmConcluirECancelar() throws NoSuchMethodException {
        Method concluir = AtendimentoService.class.getMethod("concluir", Long.class, ConcluirAtendimentoRequest.class);
        Transactional txConcluir = concluir.getAnnotation(Transactional.class);
        assertNotNull(txConcluir, "AtendimentoService.concluir deve ser anotado com @Transactional");
        assertFalse(txConcluir.readOnly(), "AtendimentoService.concluir deve ser readOnly = false");

        Method cancelar = AtendimentoService.class.getMethod("cancelar", Long.class);
        Transactional txCancelar = cancelar.getAnnotation(Transactional.class);
        assertNotNull(txCancelar, "AtendimentoService.cancelar deve ser anotado com @Transactional");
        assertFalse(txCancelar.readOnly(), "AtendimentoService.cancelar deve ser readOnly = false");
    }

    @Test
    void deveConcluirAtendimentoSemRequestComRequestVazioComEspacosEComTexto() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Sem request (null)
        Atendimento a1 = atendimentoComDoisItens(101L, StatusAtendimento.AGENDADO);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(101L, 1L)).thenReturn(Optional.of(a1));
        AtendimentoResponse r1 = atendimentoService.concluir(101L, null);
        assertEquals(StatusAtendimento.CONCLUIDO, r1.status());
        assertNull(r1.anotacoesTecnicas());
        assertEquals(new BigDecimal("215.25"), r1.valorTotal());

        // Request com anotacoesTecnicas null
        Atendimento a2 = atendimentoComDoisItens(102L, StatusAtendimento.AGENDADO);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(102L, 1L)).thenReturn(Optional.of(a2));
        AtendimentoResponse r2 = atendimentoService.concluir(102L, new ConcluirAtendimentoRequest(null));
        assertEquals(StatusAtendimento.CONCLUIDO, r2.status());
        assertNull(r2.anotacoesTecnicas());

        // Request com espaços em branco
        Atendimento a3 = atendimentoComDoisItens(103L, StatusAtendimento.AGENDADO);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(103L, 1L)).thenReturn(Optional.of(a3));
        AtendimentoResponse r3 = atendimentoService.concluir(103L, new ConcluirAtendimentoRequest("   \t  "));
        assertEquals(StatusAtendimento.CONCLUIDO, r3.status());
        assertNull(r3.anotacoesTecnicas());

        // Request com texto preenchido
        Atendimento a4 = atendimentoComDoisItens(104L, StatusAtendimento.AGENDADO);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(104L, 1L)).thenReturn(Optional.of(a4));
        AtendimentoResponse r4 = atendimentoService.concluir(104L,
                new ConcluirAtendimentoRequest("  Coloração 7.1 + OX 20vol  "));
        assertEquals(StatusAtendimento.CONCLUIDO, r4.status());
        assertEquals("Coloração 7.1 + OX 20vol", r4.anotacoesTecnicas());
        assertEquals(2, r4.itens().size());
        assertEquals(new BigDecimal("80.00"), r4.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("135.25"), r4.itens().get(1).precoPraticado());

        verify(atendimentoRepository, times(4)).save(any(Atendimento.class));
    }

    @Test
    void deveConcluirECancelarMesmoComClienteEServicosInativadosEReajustadosNoCatalogo() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        Atendimento aConcluir = atendimentoComDoisItens(201L, StatusAtendimento.AGENDADO);
        Atendimento aCancelar = atendimentoComDoisItens(202L, StatusAtendimento.AGENDADO);

        // Inativa cliente/serviços e reajusta preços após o agendamento
        clienteA.setAtivo(Boolean.FALSE);
        corteA.inativar();
        corteA.setPrecoPadrao(new BigDecimal("120.00"));
        coloracaoA.inativar();
        coloracaoA.setPrecoPadrao(new BigDecimal("250.00"));

        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(201L, 1L)).thenReturn(Optional.of(aConcluir));
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(202L, 1L)).thenReturn(Optional.of(aCancelar));

        AtendimentoResponse concluido = atendimentoService.concluir(201L, new ConcluirAtendimentoRequest("OK"));
        assertEquals(StatusAtendimento.CONCLUIDO, concluido.status());
        assertEquals(new BigDecimal("215.25"), concluido.valorTotal());
        assertEquals(new BigDecimal("80.00"), concluido.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("135.25"), concluido.itens().get(1).precoPraticado());

        AtendimentoResponse cancelado = atendimentoService.cancelar(202L);
        assertEquals(StatusAtendimento.CANCELADO, cancelado.status());
        assertEquals(new BigDecimal("215.25"), cancelado.valorTotal());
        assertEquals(new BigDecimal("80.00"), cancelado.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("135.25"), cancelado.itens().get(1).precoPraticado());

        verify(atendimentoRepository, times(2)).save(any(Atendimento.class));
    }

    @Test
    void deveCancelarAtendimentoAgendadoPreservandoAnotacoesItensEValores() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Atendimento atendimento = atendimentoComDoisItens(301L, StatusAtendimento.AGENDADO);
        atendimento.setAnotacoesTecnicas("Nota existente");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(301L, 1L)).thenReturn(Optional.of(atendimento));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        AtendimentoResponse response = atendimentoService.cancelar(301L);

        assertEquals(StatusAtendimento.CANCELADO, response.status());
        assertEquals("Nota existente", response.anotacoesTecnicas());
        assertEquals(2, response.itens().size());
        assertEquals(new BigDecimal("215.25"), response.valorTotal());
        verify(atendimentoRepository, times(1)).save(atendimento);
    }

    @Test
    void deveBloquearTodasAsTransicoesInvalidasSemChamarSave() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        Atendimento concluido = atendimentoComDoisItens(401L, StatusAtendimento.CONCLUIDO);
        concluido.setAnotacoesTecnicas("Fórmula preservada");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(401L, 1L)).thenReturn(Optional.of(concluido));

        Atendimento cancelado = atendimentoComDoisItens(402L, StatusAtendimento.CANCELADO);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(402L, 1L)).thenReturn(Optional.of(cancelado));

        assertThrows(InvalidAtendimentoStatusTransitionException.class, () -> atendimentoService.cancelar(401L));
        assertThrows(InvalidAtendimentoStatusTransitionException.class,
                () -> atendimentoService.concluir(401L, new ConcluirAtendimentoRequest("Tentativa sobrescrita")));
        assertThrows(InvalidAtendimentoStatusTransitionException.class,
                () -> atendimentoService.concluir(402L, new ConcluirAtendimentoRequest("Nota indevida")));
        assertThrows(InvalidAtendimentoStatusTransitionException.class, () -> atendimentoService.cancelar(402L));

        assertEquals("Fórmula preservada", concluido.getAnotacoesTecnicas());
        assertNull(cancelado.getAnotacoesTecnicas());
        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void devePriorizarIsolamentoENaoEncontradoAntesDaMaquinaDeEstados() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        // Atendimento inexistente ou pertencente à outra profissional (mesmo que CONCLUIDO/CANCELADO no banco)
        // nunca é retornado pela consulta filtrada por usuarioId.
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(888L, 1L)).thenReturn(Optional.empty());

        assertThrows(DomainResourceNotFoundException.class,
                () -> atendimentoService.concluir(999L, new ConcluirAtendimentoRequest("nota")));
        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.cancelar(999L));

        assertThrows(DomainResourceNotFoundException.class,
                () -> atendimentoService.concluir(888L, new ConcluirAtendimentoRequest("nota")));
        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.cancelar(888L));

        verify(atendimentoRepository, never()).save(any());
    }
}
