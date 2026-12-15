package com.br.lfp.jujubas.catalogo.service;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.catalogo.dto.ServicoRequest;
import com.br.lfp.jujubas.catalogo.dto.ServicoResponse;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Regras de negócio do catálogo de serviços com isolamento estrito por
 * cabeleireira autenticada e exclusão lógica.
 */
@Service
@RequiredArgsConstructor
public class ServicoService {

    private static final String RESOURCE_NAME = "Serviço";

    private final ServicoRepository servicoRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final DomainOwnershipGuard domainOwnershipGuard;

    @Transactional
    public ServicoResponse criar(ServicoRequest request) {
        Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference();
        Servico novoServico = Servico.builder()
                .usuario(proprietaria)
                .categoria(request.categoria().trim())
                .nomeVariacao(request.nomeVariacao().trim())
                .precoPadrao(normalizarPreco(request.precoPadrao()))
                .diasRecorrencia(request.diasRecorrencia())
                .ativo(Boolean.TRUE)
                .build();

        Servico salvo = servicoRepository.save(novoServico);
        return ServicoResponse.from(salvo);
    }

    @Transactional(readOnly = true)
    public List<ServicoResponse> listar(String categoria, String busca) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        String categoriaNormalizada = normalizarFiltro(categoria);
        String buscaNormalizada = normalizarFiltro(busca);

        List<Servico> servicos;
        if (categoriaNormalizada != null && buscaNormalizada != null) {
            servicos = servicoRepository.buscarAtivosPorUsuarioCategoriaENomeVariacao(
                    usuarioId, categoriaNormalizada, buscaNormalizada);
        } else if (categoriaNormalizada != null) {
            servicos = servicoRepository.findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(
                    usuarioId, categoriaNormalizada);
        } else if (buscaNormalizada != null) {
            servicos = servicoRepository.buscarAtivosPorUsuarioENomeVariacao(
                    usuarioId, buscaNormalizada);
        } else {
            servicos = servicoRepository.findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(usuarioId);
        }

        return servicos.stream()
                .map(ServicoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ServicoResponse buscarPorId(Long id) {
        return ServicoResponse.from(buscarServicoAtivoDaUsuaria(id));
    }

    @Transactional
    public ServicoResponse atualizar(Long id, ServicoRequest request) {
        Servico servico = buscarServicoAtivoDaUsuaria(id);
        servico.setCategoria(request.categoria().trim());
        servico.setNomeVariacao(request.nomeVariacao().trim());
        servico.setPrecoPadrao(normalizarPreco(request.precoPadrao()));
        servico.setDiasRecorrencia(request.diasRecorrencia());

        Servico atualizado = servicoRepository.save(servico);
        return ServicoResponse.from(atualizado);
    }

    @Transactional
    public void inativar(Long id) {
        Servico servico = buscarServicoAtivoDaUsuaria(id);
        servico.inativar();
        servicoRepository.save(servico);
    }

    private Servico buscarServicoAtivoDaUsuaria(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        return domainOwnershipGuard.requireOwned(
                servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId),
                RESOURCE_NAME);
    }

    private static BigDecimal normalizarPreco(BigDecimal preco) {
        return preco.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String normalizarFiltro(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}