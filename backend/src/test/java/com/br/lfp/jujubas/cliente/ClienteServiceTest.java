package com.br.lfp.jujubas.cliente;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.cliente.dto.ClienteRequest;
import com.br.lfp.jujubas.cliente.dto.ClienteResponse;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.cliente.service.ClienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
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
class ClienteServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private ClienteService clienteService;

    private Usuario cabeleireira;

    @BeforeEach
    void setUp() {
        DomainOwnershipGuard domainOwnershipGuard = new DomainOwnershipGuard(authenticatedUserProvider);
        clienteService = new ClienteService(clienteRepository, authenticatedUserProvider, domainOwnershipGuard);
        cabeleireira = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
    }

    @Test
    void deveCriarClienteComCamposNormalizadosEProprietariaAutenticada() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });

        ClienteRequest request = new ClienteRequest(
                "  Maria Oliveira  ",
                " (11) 99999-8888 ",
                LocalDate.of(1992, 5, 14),
                "  Prefere sem amônia  ");

        ClienteResponse response = clienteService.criar(request);

        ArgumentCaptor<Cliente> captor = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteRepository).save(captor.capture());
        Cliente persistida = captor.getValue();

        assertSame(cabeleireira, persistida.getUsuario());
        assertEquals("Maria Oliveira", persistida.getNome());
        assertEquals("(11) 99999-8888", persistida.getTelefone());
        assertEquals(LocalDate.of(1992, 5, 14), persistida.getDataNascimento());
        assertEquals("Prefere sem amônia", persistida.getObservacoesGerais());
        assertTrue(persistida.getAtivo());

        assertEquals(10L, response.id());
        assertEquals("Maria Oliveira", response.nome());
    }

    @Test
    void deveCriarClienteSemOpcionaisENormalizarObservacaoEmBrancoParaNulo() {
        when(authenticatedUserProvider.getCurrentUserReference()).thenReturn(cabeleireira);
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            c.setId(11L);
            return c;
        });

        ClienteRequest request = new ClienteRequest("Ana", "11988887777", null, "   ");
        ClienteResponse response = clienteService.criar(request);

        assertNull(response.dataNascimento());
        assertNull(response.observacoesGerais());
    }

    @Test
    void deveListarTodasAtivasQuandoBuscaNulaOuEmBranco() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Cliente ana = Cliente.builder().id(1L).usuario(cabeleireira).nome("Ana").telefone("11911111111").build();
        when(clienteRepository.findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(1L)).thenReturn(List.of(ana));

        List<ClienteResponse> semFiltro = clienteService.listar(null);
        List<ClienteResponse> buscaBranco = clienteService.listar("   ");

        assertEquals(1, semFiltro.size());
        assertEquals(1, buscaBranco.size());
        verify(clienteRepository, never()).buscarAtivasPorUsuarioETermo(anyLong(), any());
    }

    @Test
    void deveBuscarAtivasComTermoLimpoQuandoBuscaPreenchida() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Cliente maria = Cliente.builder().id(2L).usuario(cabeleireira).nome("Maria").telefone("11999998888").build();
        when(clienteRepository.buscarAtivasPorUsuarioETermo(1L, "Maria")).thenReturn(List.of(maria));

        List<ClienteResponse> resultado = clienteService.listar("  Maria  ");

        assertEquals(1, resultado.size());
        assertEquals("Maria", resultado.getFirst().nome());
        verify(clienteRepository).buscarAtivasPorUsuarioETermo(1L, "Maria");
    }

    @Test
    void deveBuscarAtualizarEInativarClientePropriaAtiva() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        Cliente existente = Cliente.builder()
                .id(5L)
                .usuario(cabeleireira)
                .nome("Clara")
                .telefone("11900001111")
                .dataNascimento(LocalDate.of(1995, 1, 10))
                .observacoesGerais("Obs inicial")
                .ativo(Boolean.TRUE)
                .build();
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(5L, 1L)).thenReturn(Optional.of(existente));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        ClienteResponse detalhe = clienteService.buscarPorId(5L);
        assertEquals("Clara", detalhe.nome());

        ClienteRequest update = new ClienteRequest(" Clara Souza ", " 11922223333 ", null, "");
        ClienteResponse atualizada = clienteService.atualizar(5L, update);

        assertEquals("Clara Souza", atualizada.nome());
        assertEquals("11922223333", atualizada.telefone());
        assertNull(atualizada.dataNascimento());
        assertNull(atualizada.observacoesGerais());
        assertSame(cabeleireira, existente.getUsuario());
        assertTrue(existente.getAtivo());

        clienteService.inativar(5L);
        assertFalse(existente.getAtivo());
        verify(clienteRepository, never()).deleteById(anyLong());
        verify(clienteRepository, never()).deleteByIdAndUsuarioId(anyLong(), anyLong());
    }

    @Test
    void deveLancarNotFoundQuandoClienteAusenteInativaOuDeOutraProfissional() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(DomainResourceNotFoundException.class, () -> clienteService.buscarPorId(99L));
        assertThrows(DomainResourceNotFoundException.class,
                () -> clienteService.atualizar(99L, new ClienteRequest("Nome", "11999990000", null, null)));
        assertThrows(DomainResourceNotFoundException.class, () -> clienteService.inativar(99L));
    }
}
