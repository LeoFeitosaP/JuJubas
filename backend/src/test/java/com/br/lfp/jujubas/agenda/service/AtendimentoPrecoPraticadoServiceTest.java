package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.AtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.ItemAtendimentoRequest;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários espelhados do módulo agenda/service para o card [S3-02]:
 * gravação transacional de múltiplos itens, fotografia de precoPraticado,
 * cálculo automático de valorTotal e isolamento fail-fast.
 */
@ExtendWith(MockitoExtension.class)
class AtendimentoPrecoPraticadoServiceTest {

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
    private Cliente clienteAtiva;
    private Servico corte;
    private Servico coloracao;
    private Servico hidratacao;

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
        clienteAtiva = Cliente.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .nome("Maria Silva")
                .telefone("(11) 99999-8888")
                .ativo(Boolean.TRUE)
                .build();
        corte = Servico.builder()
                .id(20L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Feminino")
                .precoPadrao(new BigDecimal("80.00"))
                .ativo(Boolean.TRUE)
                .build();
        coloracao = Servico.builder()
                .id(21L)
                .usuario(cabeleireiraA)
                .categoria("Coloração")
                .nomeVariacao("Global")
                .precoPadrao(new BigDecimal("150.00"))
                .ativo(Boolean.TRUE)
                .build();
        hidratacao = Servico.builder()
                .id(22L)
                .usuario(cabeleireiraA)
                .categoria("Tratamento")
                .nomeVariacao("Hidratação Profunda")
                .precoPadrao(new BigDecimal("65.50"))
                .ativo(Boolean.TRUE)
                .build();
    }

    @Test
    void deveDeclararTransacaoDeEscritaEmCriarEPropagarExcecaoParaRollback() throws NoSuchMethodException {
        Method metodoCriar = AtendimentoService.class.getMethod("criar", AtendimentoRequest.class);
        Transactional transactional = metodoCriar.getAnnotation(Transactional.class);

        assertNotNull(transactional, "AtendimentoService.criar deve ser anotado com @Transactional");
        assertFalse(transactional.readOnly(), "AtendimentoService.criar deve abrir transação de leitura e escrita");

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(atendimentoRepository.save(any(Atendimento.class)))
                .thenThrow(new DataIntegrityViolationException("Falha simulada no flush dos itens"));

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 14, 0),
                List.of(new ItemAtendimentoRequest(20L), new ItemAtendimentoRequest(21L)));

        assertThrows(DataIntegrityViolationException.class, () -> atendimentoService.criar(request));
    }

    @Test
    void devePersistirTresServicosDistintosERepetidosEmUnicoSaveComVinculoBidirecional() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacao));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(200L);
            long nextId = 700L;
            for (ItemAtendimento item : a.getItens()) {
                item.setId(nextId++);
            }
            return a;
        });

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 9, 30),
                List.of(
                        new ItemAtendimentoRequest(20L),
                        new ItemAtendimentoRequest(21L),
                        new ItemAtendimentoRequest(22L),
                        new ItemAtendimentoRequest(20L)));

        AtendimentoResponse response = atendimentoService.criar(request);

        ArgumentCaptor<Atendimento> captor = ArgumentCaptor.forClass(Atendimento.class);
        verify(atendimentoRepository, times(1)).save(captor.capture());
        verify(servicoRepository, times(1)).findByIdAndUsuarioIdAndAtivoTrue(20L, 1L);

        Atendimento persistido = captor.getValue();
        assertEquals(StatusAtendimento.AGENDADO, persistido.getStatus());
        assertEquals(4, persistido.getItens().size());
        assertSame(corte, persistido.getItens().get(0).getServico());
        assertSame(coloracao, persistido.getItens().get(1).getServico());
        assertSame(hidratacao, persistido.getItens().get(2).getServico());
        assertSame(corte, persistido.getItens().get(3).getServico());
        assertNotSame(persistido.getItens().get(0), persistido.getItens().get(3));

        for (ItemAtendimento item : persistido.getItens()) {
            assertSame(persistido, item.getAtendimento());
        }

        assertEquals(200L, response.id());
        assertEquals(4, response.itens().size());
    }

    @Test
    void deveAbortarFailFastSemChamarSaveQuandoTerceiroItemDaListaFalha() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(999L, 1L)).thenReturn(Optional.empty());

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 10, 0),
                List.of(
                        new ItemAtendimentoRequest(20L),
                        new ItemAtendimentoRequest(21L),
                        new ItemAtendimentoRequest(999L)));

        assertThrows(DomainResourceNotFoundException.class, () -> atendimentoService.criar(request));
        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveAplicarPrecoEspecificoCortesiaECatalogoNoMesmoAtendimentoInclusiveEmServicoRepetido() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacao));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(205L);
            return a;
        });

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 11, 0),
                List.of(
                        new ItemAtendimentoRequest(20L),
                        new ItemAtendimentoRequest(21L, new BigDecimal("130.00")),
                        new ItemAtendimentoRequest(22L, BigDecimal.ZERO),
                        new ItemAtendimentoRequest(20L, new BigDecimal("60.00"))));

        AtendimentoResponse response = atendimentoService.criar(request);

        assertEquals(new BigDecimal("150.00"), coloracao.getPrecoPadrao());
        assertEquals(new BigDecimal("65.50"), hidratacao.getPrecoPadrao());
        assertEquals(new BigDecimal("80.00"), corte.getPrecoPadrao());

        assertEquals(4, response.itens().size());
        assertEquals(new BigDecimal("80.00"), response.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("130.00"), response.itens().get(1).precoPraticado());
        assertEquals(new BigDecimal("0.00"), response.itens().get(2).precoPraticado());
        assertEquals(new BigDecimal("60.00"), response.itens().get(3).precoPraticado());
    }

    @Test
    void naoDeveAlterarPrecoPraticadoDeAtendimentoRegistradoQuandoCatalogoForReajustadoOuInativado() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacao));

        final Atendimento[] armazenado = new Atendimento[1];
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(210L);
            a.getItens().get(0).setId(901L);
            a.getItens().get(1).setId(902L);
            armazenado[0] = a;
            return a;
        });

        AtendimentoRequest request = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 15, 0),
                List.of(
                        new ItemAtendimentoRequest(20L),
                        new ItemAtendimentoRequest(22L, new BigDecimal("50.00"))));

        atendimentoService.criar(request);

        // Simula reajuste de preço, renomeação e inativação posteriores no módulo catalogo
        corte.setPrecoPadrao(new BigDecimal("95.00"));
        hidratacao.setPrecoPadrao(new BigDecimal("99.90"));
        hidratacao.setNomeVariacao("Hidratação Premium");
        hidratacao.inativar();

        assertEquals(new BigDecimal("80.00"), armazenado[0].getItens().get(0).getPrecoPraticado());
        assertEquals(new BigDecimal("50.00"), armazenado[0].getItens().get(1).getPrecoPraticado());

        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(210L, 1L))
                .thenReturn(Optional.of(armazenado[0]));
        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(1L))
                .thenReturn(List.of(armazenado[0]));

        AtendimentoResponse detalhado = atendimentoService.buscarPorId(210L);
        List<AtendimentoResponse> listados = atendimentoService.listar(null, null, null);

        assertEquals(new BigDecimal("80.00"), detalhado.itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("50.00"), detalhado.itens().get(1).precoPraticado());
        assertEquals(new BigDecimal("130.00"), detalhado.valorTotal());
        assertEquals(new BigDecimal("80.00"), listados.get(0).itens().get(0).precoPraticado());
        assertEquals(new BigDecimal("50.00"), listados.get(0).itens().get(1).precoPraticado());
        assertEquals(new BigDecimal("130.00"), listados.get(0).valorTotal());
    }

    @Test
    void deveCalcularValorTotalExatoComCentavosECortesiaTotalNoServidor() {
        Servico finalizacao = Servico.builder()
                .id(23L)
                .usuario(cabeleireiraA)
                .categoria("Finalização")
                .nomeVariacao("Escova Modelada")
                .precoPadrao(new BigDecimal("60.25"))
                .ativo(Boolean.TRUE)
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracao));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacao));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(23L, 1L)).thenReturn(Optional.of(finalizacao));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            a.setId(220L);
            return a;
        });

        AtendimentoResponse comCentavos = atendimentoService.criar(new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 16, 0),
                List.of(
                        new ItemAtendimentoRequest(22L, new BigDecimal("45.50")),
                        new ItemAtendimentoRequest(21L, new BigDecimal("120.00")),
                        new ItemAtendimentoRequest(23L))));
        assertEquals(new BigDecimal("225.75"), comCentavos.valorTotal());

        AtendimentoResponse somenteCortesia = atendimentoService.criar(new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 17, 0),
                List.of(
                        new ItemAtendimentoRequest(22L, BigDecimal.ZERO),
                        new ItemAtendimentoRequest(23L, new BigDecimal("0.00")))));
        assertEquals(new BigDecimal("0.00"), somenteCortesia.valorTotal());
    }

    @Test
    void deveBloquearVinculacaoDeServicoDeOutraCabeleireiraOuInativoMesmoComPrecoEspecificoSemGravarNada() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteAtiva));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corte));
        // Serviço 90L pertence à Cabeleireira B e serviço 29L está inativo no catálogo de A
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(90L, 1L)).thenReturn(Optional.empty());
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(29L, 1L)).thenReturn(Optional.empty());

        AtendimentoRequest tentativaComServicoAlheio = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 18, 0),
                List.of(
                        new ItemAtendimentoRequest(20L),
                        new ItemAtendimentoRequest(90L, new BigDecimal("100.00"))));

        DomainResourceNotFoundException exAlheio = assertThrows(
                DomainResourceNotFoundException.class,
                () -> atendimentoService.criar(tentativaComServicoAlheio));
        assertFalse(exAlheio.getMessage().contains("500"), "Não deve vazar dados do serviço de outra profissional");

        AtendimentoRequest tentativaComServicoInativo = new AtendimentoRequest(
                10L,
                LocalDateTime.of(2026, 12, 23, 18, 30),
                List.of(
                        new ItemAtendimentoRequest(20L, new BigDecimal("75.00")),
                        new ItemAtendimentoRequest(29L)));

        assertThrows(
                DomainResourceNotFoundException.class,
                () -> atendimentoService.criar(tentativaComServicoInativo));

        verify(atendimentoRepository, never()).save(any());
    }
}
