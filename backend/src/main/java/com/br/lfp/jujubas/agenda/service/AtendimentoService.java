package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.AtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.AtualizarAnotacoesTecnicasRequest;
import com.br.lfp.jujubas.agenda.dto.ConcluirAtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.HistoricoAtendimentoClienteResponse;
import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.exception.InvalidAgendaFilterException;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Regras de negócio de criação, listagem filtrada e detalhamento de atendimentos
 * com isolamento estrito por cabeleireira autenticada.
 */
@Service
@RequiredArgsConstructor
public class AtendimentoService {

    private static final String RESOURCE_NAME = "Atendimento";
    private static final String CLIENTE_RESOURCE_NAME = "Cliente";
    private static final String SERVICO_RESOURCE_NAME = "Serviço";

    private final AtendimentoRepository atendimentoRepository;
    private final ClienteRepository clienteRepository;
    private final ServicoRepository servicoRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final DomainOwnershipGuard domainOwnershipGuard;

    @Transactional
    public AtendimentoResponse criar(AtendimentoRequest request) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference();

        Cliente cliente = domainOwnershipGuard.requireOwned(
                clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(request.clienteId(), usuarioId),
                CLIENTE_RESOURCE_NAME);

        Map<Long, Servico> servicosCache = new HashMap<>();
        List<ItemSolicitadoResolvido> itensResolvidos = request.servicos().stream()
                .map(itemRequest -> new ItemSolicitadoResolvido(
                        servicosCache.computeIfAbsent(
                                itemRequest.servicoId(),
                                id -> domainOwnershipGuard.requireOwned(
                                        servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId),
                                        SERVICO_RESOURCE_NAME)),
                        itemRequest.precoPraticado()))
                .toList();

        Atendimento novoAtendimento = Atendimento.builder()
                .usuario(proprietaria)
                .cliente(cliente)
                .dataHora(request.dataHora())
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("0.00"))
                .build();

        for (ItemSolicitadoResolvido itemResolvido : itensResolvidos) {
            ItemAtendimento item = ItemAtendimento.registrar(
                    itemResolvido.servico(),
                    itemResolvido.precoPraticado());
            novoAtendimento.adicionarItem(item);
        }
        novoAtendimento.recalcularValorTotal();

        Atendimento salvo = atendimentoRepository.save(novoAtendimento);
        return AtendimentoResponse.from(salvo);
    }

    private record ItemSolicitadoResolvido(Servico servico, BigDecimal precoPraticado) {
    }

    @Transactional(readOnly = true)
    public List<AtendimentoResponse> listar(LocalDate data, LocalDate inicio, LocalDate fim) {
        validarFiltrosPeriodo(data, inicio, fim);
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();

        List<Atendimento> atendimentos;
        if (data != null) {
            atendimentos = atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                    usuarioId, data.atStartOfDay(), data.plusDays(1).atStartOfDay());
        } else if (inicio != null && fim != null) {
            atendimentos = atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                    usuarioId, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay());
        } else {
            atendimentos = atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(usuarioId);
        }

        return atendimentos.stream()
                .map(AtendimentoResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AtendimentoResponse buscarPorId(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Atendimento atendimento = domainOwnershipGuard.requireOwned(
                atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
        return AtendimentoResponse.from(atendimento);
    }

    @Transactional
    public AtendimentoResponse concluir(Long id, ConcluirAtendimentoRequest request) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Atendimento atendimento = domainOwnershipGuard.requireOwned(
                atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
        String anotacoes = request != null ? request.anotacoesTecnicas() : null;
        atendimento.concluir(anotacoes);
        Atendimento salvo = atendimentoRepository.save(atendimento);
        return AtendimentoResponse.from(salvo);
    }

    @Transactional
    public AtendimentoResponse cancelar(Long id) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Atendimento atendimento = domainOwnershipGuard.requireOwned(
                atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
        atendimento.cancelar();
        Atendimento salvo = atendimentoRepository.save(atendimento);
        return AtendimentoResponse.from(salvo);
    }

    @Transactional
    public AtendimentoResponse atualizarAnotacoesTecnicas(Long id, AtualizarAnotacoesTecnicasRequest request) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        Atendimento atendimento = domainOwnershipGuard.requireOwned(
                atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
                RESOURCE_NAME);
        String anotacoes = request != null ? request.anotacoesTecnicas() : null;
        atendimento.atualizarAnotacoesTecnicas(anotacoes);
        Atendimento salvo = atendimentoRepository.save(atendimento);
        return AtendimentoResponse.from(salvo);
    }

    @Transactional(readOnly = true)
    public List<HistoricoAtendimentoClienteResponse> listarHistoricoPorCliente(
            Long clienteId,
            StatusAtendimento status,
            Boolean apenasComAnotacoes) {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        domainOwnershipGuard.requireOwned(
                clienteRepository.findByIdAndUsuarioId(clienteId, usuarioId),
                CLIENTE_RESOURCE_NAME);

        boolean filtrarAnotacoes = Boolean.TRUE.equals(apenasComAnotacoes);
        List<Atendimento> atendimentos;
        if (filtrarAnotacoes && status != null) {
            atendimentos = atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
                    clienteId, usuarioId, status);
        } else if (filtrarAnotacoes) {
            atendimentos = atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(
                    clienteId, usuarioId);
        } else if (status != null) {
            atendimentos = atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
                    clienteId, usuarioId, status);
        } else {
            atendimentos = atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(
                    clienteId, usuarioId);
        }

        return atendimentos.stream()
                .map(HistoricoAtendimentoClienteResponse::from)
                .toList();
    }

    private static void validarFiltrosPeriodo(LocalDate data, LocalDate inicio, LocalDate fim) {
        if (data != null && (inicio != null || fim != null)) {
            throw new InvalidAgendaFilterException(
                    "Não é permitido combinar o filtro 'data' com 'inicio'/'fim'.");
        }
        if ((inicio != null) != (fim != null)) {
            throw new InvalidAgendaFilterException(
                    "Informe ambos os parâmetros 'inicio' e 'fim' para filtrar por período.");
        }
        if (inicio != null && inicio.isAfter(fim)) {
            throw new InvalidAgendaFilterException(
                    "A data de 'inicio' não pode ser posterior à data de 'fim'.");
        }
    }
}
