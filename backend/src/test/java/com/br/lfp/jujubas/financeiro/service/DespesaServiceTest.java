package com.br.lfp.jujubas.financeiro.service;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.financeiro.dto.DespesaRequest;
import com.br.lfp.jujubas.financeiro.dto.DespesaResponse;
import com.br.lfp.jujubas.financeiro.entity.Despesa;
import com.br.lfp.jujubas.financeiro.exception.InvalidDespesaFilterException;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DespesaServiceTest {

    @Mock
    private DespesaRepository despesaRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private DespesaService despesaService;
    private Usuario proprietaria;

    @BeforeEach
    void setUp() {
        DomainOwnershipGuard domainOwnershipGuard = new DomainOwnershipGuard(authenticatedUserProvider);
        despesaService = new DespesaService(despesaRepository, authenticatedUserProvider, domainOwnershipGuard);
        proprietaria = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
    }

    @Test
    void deveCriarDespesaComTrimEscalaMonetariaEVinculoProprietaria() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(proprietaria);
        when(despesaRepository.save(any(Despesa.class))).thenAnswer(inv -> {
            Despesa d = inv.getArgument(0);
            d.setId(42L);
            return d;
        });

        LocalDate data = LocalDate.of(2026, 12, 20);
        DespesaRequest request = new DespesaRequest("  Compra de tintura  ", new BigDecimal("100"), data, "  Produtos  ");

        DespesaResponse response = despesaService.criar(request);

        ArgumentCaptor<Despesa> captor = ArgumentCaptor.forClass(Despesa.class);
        verify(despesaRepository).save(captor.capture());
        Despesa salva = captor.getValue();

        assertSame(proprietaria, salva.getUsuario());
        assertEquals("Compra de tintura", salva.getDescricao());
        assertEquals(new BigDecimal("100.00"), salva.getValor());
        assertEquals(2, salva.getValor().scale());
        assertEquals(data, salva.getData());
        assertEquals("Produtos", salva.getCategoria());

        assertEquals(42L, response.id());
        assertEquals("Compra de tintura", response.descricao());
        assertEquals(new BigDecimal("100.00"), response.valor());
        assertEquals(data, response.data());
        assertEquals("Produtos", response.categoria());
    }

    @Test
    void deveNormalizarValorComUmaCasaDecimalParaDuasCasasSemArredondamento() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(proprietaria);
        when(despesaRepository.save(any(Despesa.class))).thenAnswer(inv -> {
            Despesa d = inv.getArgument(0);
            d.setId(43L);
            return d;
        });

        DespesaRequest request = new DespesaRequest(
                "Shampoo", new BigDecimal("85.5"), LocalDate.of(2026, 12, 21), "Produtos");

        DespesaResponse response = despesaService.criar(request);

        assertEquals(new BigDecimal("85.50"), response.valor());
        assertEquals(2, response.valor().scale());
    }

    @Test
    void deveDespacharParaAsOitoConsultasDoRepositorioConformeFiltros() {
        Long uid = 1L;
        LocalDate inicio = LocalDate.of(2026, 12, 1);
        LocalDate fim = LocalDate.of(2026, 12, 31);
        Despesa exemplo = Despesa.builder()
                .id(10L)
                .usuario(proprietaria)
                .descricao("Energia")
                .valor(new BigDecimal("312.45"))
                .data(LocalDate.of(2026, 12, 15))
                .categoria("Energia")
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(uid);
        when(despesaRepository.findAllByUsuarioIdOrderByDataDesc(uid)).thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(uid, inicio))
                .thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(uid, fim))
                .thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndPeriodoOrderByDataDesc(uid, inicio, fim))
                .thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(uid, "Energia"))
                .thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, inicio, "Energia")).thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, fim, "Energia")).thenReturn(List.of(exemplo));
        when(despesaRepository.findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, inicio, fim, "Energia")).thenReturn(List.of(exemplo));

        assertEquals(1, despesaService.listar(null, null, null).size());
        assertEquals(1, despesaService.listar(null, null, "   ").size());
        assertEquals(1, despesaService.listar(inicio, null, null).size());
        assertEquals(1, despesaService.listar(null, fim, null).size());
        assertEquals(1, despesaService.listar(inicio, fim, null).size());
        assertEquals(1, despesaService.listar(null, null, "  Energia  ").size());
        assertEquals(1, despesaService.listar(inicio, null, " Energia ").size());
        assertEquals(1, despesaService.listar(null, fim, "Energia").size());
        assertEquals(1, despesaService.listar(inicio, fim, "  Energia").size());

        verify(despesaRepository).findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(uid, inicio);
        verify(despesaRepository).findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(uid, fim);
        verify(despesaRepository).findAllByUsuarioIdAndPeriodoOrderByDataDesc(uid, inicio, fim);
        verify(despesaRepository).findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(uid, "Energia");
        verify(despesaRepository).findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, inicio, "Energia");
        verify(despesaRepository).findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, fim, "Energia");
        verify(despesaRepository).findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(
                uid, inicio, fim, "Energia");
    }

    @Test
    void deveAceitarInicioIgualAFimERetornarListaVaziaQuandoSemResultados() {
        LocalDate dia = LocalDate.of(2026, 12, 10);
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(despesaRepository.findAllByUsuarioIdAndPeriodoOrderByDataDesc(1L, dia, dia)).thenReturn(List.of());

        List<DespesaResponse> resultado = despesaService.listar(dia, dia, null);

        assertTrue(resultado.isEmpty());
        verify(despesaRepository).findAllByUsuarioIdAndPeriodoOrderByDataDesc(1L, dia, dia);
    }

    @Test
    void deveRejeitarInicioPosteriorAFimSemConsultarRepositorio() {
        LocalDate inicio = LocalDate.of(2026, 12, 31);
        LocalDate fim = LocalDate.of(2026, 12, 1);

        InvalidDespesaFilterException ex = assertThrows(
                InvalidDespesaFilterException.class,
                () -> despesaService.listar(inicio, fim, "Produtos"));

        assertEquals("Data inicial não pode ser posterior à data final.", ex.getMessage());
        verifyNoInteractions(despesaRepository);
    }

    @Test
    void deveDetalharDespesaDaUsuariaELancarNotFoundQuandoInexistenteOuDeTerceira() {
        Despesa despesa = Despesa.builder()
                .id(15L)
                .usuario(proprietaria)
                .descricao("Aluguel")
                .valor(new BigDecimal("1800.00"))
                .data(LocalDate.of(2026, 12, 5))
                .categoria("Aluguel")
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(despesaRepository.findByIdAndUsuarioId(15L, 1L)).thenReturn(Optional.of(despesa));
        when(despesaRepository.findByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());

        DespesaResponse response = despesaService.buscarPorId(15L);
        assertEquals(15L, response.id());
        assertEquals("Aluguel", response.descricao());
        assertEquals(new BigDecimal("1800.00"), response.valor());

        assertThrows(DomainResourceNotFoundException.class, () -> despesaService.buscarPorId(999L));
    }

    @Test
    void deveAtualizarDespesaPreservandoProprietariaENormalizandoCampos() {
        Despesa existente = Despesa.builder()
                .id(15L)
                .usuario(proprietaria)
                .descricao("Antiga")
                .valor(new BigDecimal("50.00"))
                .data(LocalDate.of(2026, 12, 1))
                .categoria("Outros")
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(despesaRepository.findByIdAndUsuarioId(15L, 1L)).thenReturn(Optional.of(existente));
        when(despesaRepository.save(existente)).thenReturn(existente);

        LocalDate novaData = LocalDate.of(2026, 12, 19);
        DespesaRequest request = new DespesaRequest("  Água  ", new BigDecimal("120.5"), novaData, "  Utilidades  ");

        DespesaResponse response = despesaService.atualizar(15L, request);

        assertSame(proprietaria, existente.getUsuario());
        assertEquals("Água", response.descricao());
        assertEquals(new BigDecimal("120.50"), response.valor());
        assertEquals(2, response.valor().scale());
        assertEquals(novaData, response.data());
        assertEquals("Utilidades", response.categoria());

        when(despesaRepository.findByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        assertThrows(DomainResourceNotFoundException.class, () -> despesaService.atualizar(999L, request));
    }

    @Test
    void deveExcluirFisicamenteAposValidarPosseENaoExcluirQuandoInexistente() {
        Despesa existente = Despesa.builder()
                .id(15L)
                .usuario(proprietaria)
                .descricao("Café")
                .valor(new BigDecimal("35.00"))
                .data(LocalDate.of(2026, 12, 2))
                .categoria("Copa")
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(despesaRepository.findByIdAndUsuarioId(15L, 1L)).thenReturn(Optional.of(existente));
        when(despesaRepository.findByIdAndUsuarioId(77L, 1L)).thenReturn(Optional.empty());

        despesaService.excluir(15L);

        InOrder order = inOrder(despesaRepository);
        order.verify(despesaRepository).findByIdAndUsuarioId(15L, 1L);
        order.verify(despesaRepository).deleteByIdAndUsuarioId(15L, 1L);

        assertThrows(DomainResourceNotFoundException.class, () -> despesaService.excluir(77L));
        verify(despesaRepository, never()).deleteByIdAndUsuarioId(77L, 1L);
    }
}
