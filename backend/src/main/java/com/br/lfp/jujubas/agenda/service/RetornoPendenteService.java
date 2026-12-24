package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.RetornoPendenteResponse;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Regras de elegibilidade, consolidação e priorização dos alertas de retorno pendente
 * com isolamento estrito por cabeleireira autenticada.
 */
@Service
public class RetornoPendenteService {

    private static final Comparator<RetornoPendenteCandidato> MAIS_RECENTE =
            Comparator.comparing(RetornoPendenteCandidato::dataHora)
                    .thenComparing(RetornoPendenteCandidato::atendimentoId);

    private static final Comparator<RetornoPendenteResponse> MAIS_URGENTE_POR_CLIENTE =
            Comparator.comparing(RetornoPendenteResponse::dataPrevistaRetorno)
                    .thenComparing(RetornoPendenteResponse::dataUltimoAtendimento, Comparator.reverseOrder())
                    .thenComparing(RetornoPendenteResponse::servicoId);

    private static final Comparator<RetornoPendenteResponse> ORDEM_DASHBOARD =
            Comparator.comparing(RetornoPendenteResponse::diasEmAtraso, Comparator.reverseOrder())
                    .thenComparing(RetornoPendenteResponse::nome, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(RetornoPendenteResponse::nome)
                    .thenComparing(RetornoPendenteResponse::clienteId);

    private final AtendimentoRepository atendimentoRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final Clock clock;

    @Autowired
    public RetornoPendenteService(
            AtendimentoRepository atendimentoRepository,
            AuthenticatedUserProvider authenticatedUserProvider) {
        this(atendimentoRepository, authenticatedUserProvider, Clock.systemDefaultZone());
    }

    RetornoPendenteService(
            AtendimentoRepository atendimentoRepository,
            AuthenticatedUserProvider authenticatedUserProvider,
            Clock clock) {
        this.atendimentoRepository = atendimentoRepository;
        this.authenticatedUserProvider = authenticatedUserProvider;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<RetornoPendenteResponse> listarRetornosPendentes() {
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();
        LocalDate hoje = LocalDate.now(clock);
        LocalDateTime inicioDeHoje = hoje.atStartOfDay();

        List<RetornoPendenteCandidato> candidatos = atendimentoRepository.findCandidatosRetornoPendente(
                usuarioId,
                StatusAtendimento.CONCLUIDO,
                StatusAtendimento.AGENDADO,
                inicioDeHoje);

        Map<ClienteServicoKey, RetornoPendenteCandidato> ultimosPorClienteEServico = new HashMap<>();
        for (RetornoPendenteCandidato candidato : candidatos) {
            if (candidato.diasRecorrencia() == null || candidato.diasRecorrencia() <= 0) {
                continue;
            }
            ClienteServicoKey chave = new ClienteServicoKey(candidato.clienteId(), candidato.servicoId());
            ultimosPorClienteEServico.merge(
                    chave,
                    candidato,
                    (atual, novo) -> MAIS_RECENTE.compare(novo, atual) > 0 ? novo : atual);
        }

        Map<Long, RetornoPendenteResponse> maisUrgentePorCliente = new HashMap<>();
        for (RetornoPendenteCandidato candidato : ultimosPorClienteEServico.values()) {
            LocalDate dataUltimoAtendimento = candidato.dataHora().toLocalDate();
            LocalDate dataPrevistaRetorno = dataUltimoAtendimento.plusDays(candidato.diasRecorrencia());
            if (dataPrevistaRetorno.isAfter(hoje)) {
                continue;
            }
            long diasEmAtraso = ChronoUnit.DAYS.between(dataPrevistaRetorno, hoje);
            RetornoPendenteResponse alerta = new RetornoPendenteResponse(
                    candidato.clienteId(),
                    candidato.nome(),
                    candidato.telefone(),
                    candidato.servicoId(),
                    candidato.categoria(),
                    candidato.nomeVariacao(),
                    candidato.diasRecorrencia(),
                    dataUltimoAtendimento,
                    dataPrevistaRetorno,
                    diasEmAtraso);

            maisUrgentePorCliente.merge(
                    alerta.clienteId(),
                    alerta,
                    (atual, novo) -> MAIS_URGENTE_POR_CLIENTE.compare(novo, atual) < 0 ? novo : atual);
        }

        return maisUrgentePorCliente.values().stream()
                .sorted(ORDEM_DASHBOARD)
                .toList();
    }

    private record ClienteServicoKey(Long clienteId, Long servicoId) {
    }
}
