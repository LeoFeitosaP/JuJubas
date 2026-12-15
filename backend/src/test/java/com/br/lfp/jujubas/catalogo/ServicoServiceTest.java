package com.br.lfp.jujubas.catalogo;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.catalogo.dto.ServicoRequest;
import com.br.lfp.jujubas.catalogo.dto.ServicoResponse;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.catalogo.service.ServicoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicoServiceTest {

    @Mock
    private ServicoRepository servicoRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private ServicoService servicoService;

    private Usuario cabeleireira;

    @BeforeEach
    void setUp() {
        DomainOwnershipGuard domainOwnershipGuard = new DomainOwnershipGuard(authenticatedUserProvider);
        servicoService = new ServicoService(servicoRepository, authenticatedUserProvider, domainOwnershipGuard);
        cabeleireira = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
    }

    @Test
    void deveCriarServicoComCamposNormalizadosEscalaMonetariaEProprietariaAutenticada() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(servicoRepository.save(any(Servico.class))).thenAnswer(inv -> {
            Servico s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });

        ServicoRequest request = new ServicoRequest(
                "  Coloração  ",
                "  Retoque de Raiz  ",
                new BigDecimal("180"),
                45);

        ServicoResponse response = servicoService.criar(request);

        ArgumentCaptor<Servico> captor = ArgumentCaptor.forClass(Servico.class);
        verify(servicoRepository).save(captor.capture());
        Servico persistido = captor.getValue();

        assertSame(cabeleireira, persistido.getUsuario());
        assertEquals("Coloração", persistido.getCategoria());
        assertEquals("Retoque de Raiz", persistido.getNomeVariacao());
        assertEquals(new BigDecimal("180.00"), persistido.getPrecoPadrao());
        assertEquals(45, persistido.getDiasRecorrencia());
        assertTrue(persistido.getAtivo());

        assertEquals(10L, response.id());
        assertEquals("Coloração", response.categoria());
        assertEquals("Retoque de Raiz", response.nomeVariacao());
        assertEquals(new BigDecimal("180.00"), response.precoPadrao());
        assertEquals(45, response.diasRecorrencia());
    }

    @Test
    void deveCriarServicoComPrecoZeroESemRecorrencia() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(servicoRepository.save(any(Servico.class))).thenAnswer(inv -> {
            Servico s = inv.getArgument(0);
            s.setId(11L);
            return s;
        });

        ServicoRequest request = new ServicoRequest("Avaliação", "Teste de Mecha", BigDecimal.ZERO, null);
        ServicoResponse response = servicoService.criar(request);

        assertEquals(new BigDecimal("0.00"), response.precoPadrao());
        assertNull(response.diasRecorrencia());
    }

    @Test
    void deveListarComTodasAsCombinacoesDeFiltrosDeCategoriaEBusca() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Servico corte = Servico.builder()
                .id(1L)
                .usuario(cabeleireira)
                .categoria("Corte")
                .nomeVariacao("Com Tratamento")
                .precoPadrao(new BigDecimal("120.00"))
                .diasRecorrencia(120)
                .build();
        when(servicoRepository.findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(1L))
                .thenReturn(List.of(corte));
        when(servicoRepository.findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(1L, "Corte"))
                .thenReturn(List.of(corte));
        when(servicoRepository.buscarAtivosPorUsuarioENomeVariacao(1L, "Tratamento"))
                .thenReturn(List.of(corte));
        when(servicoRepository.buscarAtivosPorUsuarioCategoriaENomeVariacao(1L, "Corte", "Tratamento"))
                .thenReturn(List.of(corte));

        assertEquals(1, servicoService.listar(null, null).size());
        assertEquals(1, servicoService.listar("  ", "   ").size());
        assertEquals(1, servicoService.listar("  Corte  ", null).size());
        assertEquals(1, servicoService.listar("", "  Tratamento ").size());
        assertEquals(1, servicoService.listar("  Corte ", " Tratamento  ").size());

        verify(servicoRepository).findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(1L, "Corte");
        verify(servicoRepository).buscarAtivosPorUsuarioENomeVariacao(1L, "Tratamento");
        verify(servicoRepository).buscarAtivosPorUsuarioCategoriaENomeVariacao(1L, "Corte", "Tratamento");
    }

    @Test
    void deveBuscarAtualizarEInativarServicoProprioAtivo() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Servico existente = Servico.builder()
                .id(5L)
                .usuario(cabeleireira)
                .categoria("Mechas")
                .nomeVariacao("Loiro Iluminado")
                .precoPadrao(new BigDecimal("420.00"))
                .diasRecorrencia(180)
                .ativo(Boolean.TRUE)
                .build();
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(5L, 1L)).thenReturn(Optional.of(existente));
        when(servicoRepository.save(any(Servico.class))).thenAnswer(inv -> inv.getArgument(0));

        ServicoResponse detalhe = servicoService.buscarPorId(5L);
        assertEquals("Mechas", detalhe.categoria());
        assertEquals(180, detalhe.diasRecorrencia());

        ServicoRequest update = new ServicoRequest(
                "  Mechas Premium  ",
                "  Moreno Iluminado com descolorante  ",
                new BigDecimal("490.5"),
                null);
        ServicoResponse atualizado = servicoService.atualizar(5L, update);

        assertEquals("Mechas Premium", atualizado.categoria());
        assertEquals("Moreno Iluminado com descolorante", atualizado.nomeVariacao());
        assertEquals(new BigDecimal("490.50"), atualizado.precoPadrao());
        assertNull(atualizado.diasRecorrencia());
        assertSame(cabeleireira, existente.getUsuario());
        assertTrue(existente.getAtivo());

        servicoService.inativar(5L);
        assertFalse(existente.getAtivo());
        verify(servicoRepository, never()).deleteById(anyLong());
        verify(servicoRepository, never()).deleteByIdAndUsuarioId(anyLong(), anyLong());
    }

    @Test
    void deveLancarNotFoundQuandoServicoAusenteInativoOuDeOutraProfissional() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(DomainResourceNotFoundException.class, () -> servicoService.buscarPorId(99L));
        assertThrows(DomainResourceNotFoundException.class,
                () -> servicoService.atualizar(99L,
                        new ServicoRequest("Corte", "Simples", new BigDecimal("80.00"), 90)));
        assertThrows(DomainResourceNotFoundException.class, () -> servicoService.inativar(99L));
    }
}
