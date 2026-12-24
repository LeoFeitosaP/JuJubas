package com.br.lfp.jujubas.cliente.service;

import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.cliente.dto.AniversarianteResponse;
import com.br.lfp.jujubas.cliente.dto.PeriodoAniversariante;
import com.br.lfp.jujubas.cliente.repository.AniversarianteCandidato;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Regras de filtragem por dia/mês (ignorando o ano), virada de mês/ano, resiliência a datas nulas
 * e ordenação cronológica dos aniversariantes com isolamento estrito por cabeleireira autenticada.
 */
@Service
public class AniversarianteService {

    private static final DateTimeFormatter DIA_MES_FORMATTER = DateTimeFormatter.ofPattern("dd/MM");

    private static final Comparator<AniversarianteOrdenado> ORDEM_CRONOLOGICA =
            Comparator.comparingInt(AniversarianteOrdenado::offset)
                    .thenComparing(item -> item.response().nome(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(item -> item.response().nome())
                    .thenComparing(item -> item.response().id());

    private final ClienteRepository clienteRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final Clock clock;

    @Autowired
    public AniversarianteService(
            ClienteRepository clienteRepository,
            AuthenticatedUserProvider authenticatedUserProvider) {
        this(clienteRepository, authenticatedUserProvider, Clock.systemDefaultZone());
    }

    AniversarianteService(
            ClienteRepository clienteRepository,
            AuthenticatedUserProvider authenticatedUserProvider,
            Clock clock) {
        this.clienteRepository = clienteRepository;
        this.authenticatedUserProvider = authenticatedUserProvider;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AniversarianteResponse> listarAniversariantes(String periodoParam) {
        PeriodoAniversariante periodo = PeriodoAniversariante.fromParam(periodoParam);
        Long usuarioId = authenticatedUserProvider.getCurrentUserId();

        LocalDate hoje = LocalDate.now(clock);
        int totalDias = (periodo == PeriodoAniversariante.DIA) ? 1 : 7;
        LocalDate fim = hoje.plusDays(totalDias - 1L);

        int mesInicio = hoje.getMonthValue();
        int diaInicio = hoje.getDayOfMonth();
        boolean cruzaMes = mesInicio != fim.getMonthValue();
        int diaFimMesInicio = cruzaMes ? hoje.lengthOfMonth() : fim.getDayOfMonth();
        int mesFim = fim.getMonthValue();
        int diaFim = fim.getDayOfMonth();

        Map<MonthDay, Integer> offsetsPorMesDia = new HashMap<>();
        for (int offset = 0; offset < totalDias; offset++) {
            offsetsPorMesDia.put(MonthDay.from(hoje.plusDays(offset)), offset);
        }

        List<AniversarianteCandidato> candidatos = clienteRepository.findCandidatosAniversariantes(
                usuarioId, mesInicio, diaInicio, diaFimMesInicio, cruzaMes, mesFim, diaFim);

        List<AniversarianteOrdenado> ordenados = new ArrayList<>();
        for (AniversarianteCandidato candidato : candidatos) {
            if (candidato == null || candidato.dataNascimento() == null) {
                continue;
            }
            Integer offset = offsetsPorMesDia.get(MonthDay.from(candidato.dataNascimento()));
            if (offset == null) {
                continue;
            }
            AniversarianteResponse response = new AniversarianteResponse(
                    candidato.id(),
                    candidato.nome(),
                    candidato.telefone(),
                    candidato.dataNascimento(),
                    DIA_MES_FORMATTER.format(candidato.dataNascimento()),
                    offset == 0);
            ordenados.add(new AniversarianteOrdenado(offset, response));
        }

        ordenados.sort(ORDEM_CRONOLOGICA);
        return ordenados.stream()
                .map(AniversarianteOrdenado::response)
                .toList();
    }

    private record AniversarianteOrdenado(int offset, AniversarianteResponse response) {
    }
}
