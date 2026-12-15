package com.br.lfp.jujubas.cliente.service;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.cliente.dto.ClienteRequest;
import com.br.lfp.jujubas.cliente.dto.ClienteResponse;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Regras de negócio de clientes com isolamento estrito por cabeleireira autenticada e exclusão lógica.
 */
@Service
@RequiredArgsConstructor
public class ClienteService {

    private static final String RESOURCE_NAME = "Cliente";

    private final ClienteRepository clienteRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final DomainOwnershipGuard domainOwnershipGuard;

    @Transactional
    public ClienteResponse criar(ClienteRequest request) {
        Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference();
        Cliente novaCliente = Cliente.builder()
                .usuario(proprietaria)
                .nome(request.nome().trim())
                .telefone(request.telefone().trim())
                .dataNascimento(request.dataNascimento())
                .observacoesGerais(normalizarTextoOpcional(request.observacoesGerais()))
                .ativo(Boolean.TRUE)
                .build();

        Cliente salva = clienteRepository.save(novaCliente);
        return ClienteResponse.from(salva);
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listar(String busca) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        List<Cliente> clientes = (busca == null || busca.isBlank())
                ? clienteRepository.findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(usuarioId)
                : clienteRepository.buscarAtivasPorUsuarioETermo(usuarioId, busca.trim());

        return clientes.stream()
                .map(ClienteResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ClienteResponse buscarPorId(Long id) {
        return ClienteResponse.from(buscarClienteAtivaDaUsuaria(id));
    }

    @Transactional
    public ClienteResponse atualizar(Long id, ClienteRequest request) {
        Cliente cliente = buscarClienteAtivaDaUsuaria(id);
        cliente.setNome(request.nome().trim());
        cliente.setTelefone(request.telefone().trim());
        cliente.setDataNascimento(request.dataNascimento());
        cliente.setObservacoesGerais(normalizarTextoOpcional(request.observacoesGerais()));

        Cliente atualizada = clienteRepository.save(cliente);
        return ClienteResponse.from(atualizada);
    }

    @Transactional
    public void inativar(Long id) {
        Cliente cliente = buscarClienteAtivaDaUsuaria(id);
        cliente.inativar();
        clienteRepository.save(cliente);
    }

    private Cliente buscarClienteAtivaDaUsuaria(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        return domainOwnershipGuard.requireOwned(
                clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId),
                RESOURCE_NAME);
    }

    private static String normalizarTextoOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
