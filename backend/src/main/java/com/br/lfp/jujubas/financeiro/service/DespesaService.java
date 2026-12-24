package com.br.lfp.jujubas.financeiro.service;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.financeiro.dto.DespesaRequest;
import com.br.lfp.jujubas.financeiro.dto.DespesaResponse;
import com.br.lfp.jujubas.financeiro.entity.Despesa;
import com.br.lfp.jujubas.financeiro.exception.InvalidDespesaFilterException;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Regras de negócio de despesas operacionais do salão com isolamento estrito por cabeleireira autenticada.
 */
@Service
@RequiredArgsConstructor
public class DespesaService {

    private static final String RESOURCE_NAME = "Despesa";

    private final DespesaRepository despesaRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final DomainOwnershipGuard domainOwnershipGuard;

    @Transactional
    public DespesaResponse criar(DespesaRequest request) {
        Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference();
        Despesa novaDespesa = Despesa.builder()
                .usuario(proprietaria)
                .descricao(request.descricao().trim())
                .valor(normalizarValor(request.valor()))
                .data(request.data())
                .categoria(request.categoria().trim())
                .build();

        Despesa salva = despesaRepository.save(novaDespesa);
        return DespesaResponse.from(salva);
    }

    @Transactional(readOnly = true)
    public List<DespesaResponse> listar(LocalDate inicio, LocalDate fim, String categoria) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new InvalidDespesaFilterException("Data inicial não pode ser posterior à data final.");
        }

        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        String categoriaNormalizada = normalizarFiltro(categoria);

        List<Despesa> despesas;
        if (categoriaNormalizada != null) {
            if (inicio != null && fim != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(
                        usuarioId, inicio, fim, categoriaNormalizada);
            } else if (inicio != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                        usuarioId, inicio, categoriaNormalizada);
            } else if (fim != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                        usuarioId, fim, categoriaNormalizada);
            } else {
                despesas = despesaRepository.findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(
                        usuarioId, categoriaNormalizada);
            }
        } else {
            if (inicio != null && fim != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndPeriodoOrderByDataDesc(
                        usuarioId, inicio, fim);
            } else if (inicio != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(
                        usuarioId, inicio);
            } else if (fim != null) {
                despesas = despesaRepository.findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(
                        usuarioId, fim);
            } else {
                despesas = despesaRepository.findAllByUsuarioIdOrderByDataDesc(usuarioId);
            }
        }

        return despesas.stream()
                .map(DespesaResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DespesaResponse buscarPorId(Long id) {
        return DespesaResponse.from(buscarDespesaDaUsuaria(id));
    }

    @Transactional
    public DespesaResponse atualizar(Long id, DespesaRequest request) {
        Despesa despesa = buscarDespesaDaUsuaria(id);
        despesa.setDescricao(request.descricao().trim());
        despesa.setValor(normalizarValor(request.valor()));
        despesa.setData(request.data());
        despesa.setCategoria(request.categoria().trim());

        Despesa atualizada = despesaRepository.save(despesa);
        return DespesaResponse.from(atualizada);
    }

    @Transactional
    public void excluir(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Despesa despesa = domainOwnershipGuard.requireOwned(
                despesaRepository.findByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
        despesaRepository.deleteByIdAndUsuarioId(despesa.getId(), usuarioId);
    }

    private Despesa buscarDespesaDaUsuaria(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        return domainOwnershipGuard.requireOwned(
                despesaRepository.findByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
    }

    private static BigDecimal normalizarValor(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String normalizarFiltro(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return valor.trim();
    }
}
