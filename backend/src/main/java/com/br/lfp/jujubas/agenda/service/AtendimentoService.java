package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.AtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.ItemAtendimentoRequest;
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
import java.math.RoundingMode;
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
        List<Servico> servicosSolicitados = request.servicos().stream()
                .map(ItemAtendimentoRequest::servicoId)
                .map(servicoId -> servicosCache.computeIfAbsent(
                        servicoId,
                        id -> domainOwnershipGuard.requireOwned(
                                servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId),
                                SERVICO_RESOURCE_NAME)))
                .toList();

        Atendimento novoAtendimento = Atendimento.builder()
                .usuario(proprietaria)
                .cliente(cliente)
                .dataHora(request.dataHora())
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("0.00"))
                .build();

        BigDecimal valorTotal = new BigDecimal("0.00");
        for (Servico servico : servicosSolicitados) {
            BigDecimal precoPraticado = servico.getPrecoPadrao().setScale(2, RoundingMode.UNNECESSARY);
            ItemAtendimento item = ItemAtendimento.builder()
                    .servico(servico)
                    .precoPraticado(precoPraticado)
                    .build();
            novoAtendimento.adicionarItem(item);
            valorTotal = valorTotal.add(precoPraticado);
        }
        novoAtendimento.setValorTotal(valorTotal.setScale(2, RoundingMode.UNNECESSARY));

        Atendimento salvo = atendimentoRepository.save(novoAtendimento);
        return AtendimentoResponse.from(salvo);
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
