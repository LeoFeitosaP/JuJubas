package com.br.lfp.jujubas.agenda.service;

import com.br.lfp.jujubas.agenda.dto.RetornoPendenteResponse;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Testes unitários determinísticos de {@link RetornoPendenteService} (card [S4-01]).
 */
@ExtendWith(MockitoExtension.class)
class RetornoPendenteServiceTest {

    private static final ZoneId ZONE_ID = ZoneId.of("America/Sao_Paulo");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-24T13:00:00Z"), ZONE_ID);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 24);
    private static final LocalDateTime INICIO_DE_HOJE = HOJE.atStartOfDay();

    @Mock
    private AtendimentoRepository atendimentoRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private RetornoPendenteService retornoPendenteService;

    @BeforeEach
    void setUp() {
        retornoPendenteService = new RetornoPendenteService(
                atendimentoRepository,
                authenticatedUserProvider,
                FIXED_CLOCK);
    }

    @Test
    void deveSerTransactionalReadOnly() throws NoSuchMethodException {
        Method method = RetornoPendenteService.class.getMethod("listarRetornosPendentes");
        Transactional transactional = method.getAnnotation(Transactional.class);
        assertNotNull(transactional, "listarRetornosPendentes deve ser anotado com @Transactional");
        assertTrue(transactional.readOnly(), "listarRetornosPendentes deve ser readOnly = true");
    }

    @Test
    void deveCalcularAtrasoFronteiraHojeExcluirPrazoFuturoEOrdenarPorPrioridade() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        RetornoPendenteCandidato vencendoHoje = new RetornoPendenteCandidato(
                19L, "Ana Beatriz", "11988887777",
                7L, "Corte", "Corte Feminino", 30,
                101L, LocalDateTime.of(2026, 11, 24, 15, 0));

        RetornoPendenteCandidato atraso14Dias = new RetornoPendenteCandidato(
                12L, "Mariana Oliveira", "(11) 99999-1234",
                4L, "Coloração", "Retoque de Raiz", 30,
                102L, LocalDateTime.of(2026, 11, 10, 10, 30));

        RetornoPendenteCandidato mesmoAtrasoNomeZ = new RetornoPendenteCandidato(
                15L, "Zuleika Santos", "11977776666",
                4L, "Coloração", "Retoque de Raiz", 30,
                103L, LocalDateTime.of(2026, 11, 10, 9, 0));

        RetornoPendenteCandidato mesmoAtrasoMesmoNomeIdMenor = new RetornoPendenteCandidato(
                11L, "ana beatriz", "11911112222",
                7L, "Corte", "Corte Feminino", 30,
                104L, LocalDateTime.of(2026, 11, 24, 9, 0));

        RetornoPendenteCandidato mesmoAtrasoMesmoNomeExato = new RetornoPendenteCandidato(
                9L, "Ana Beatriz", "11933332222",
                7L, "Corte", "Corte Feminino", 30,
                106L, LocalDateTime.of(2026, 11, 24, 8, 0));

        RetornoPendenteCandidato vencendoAmanha = new RetornoPendenteCandidato(
                20L, "Carla Dentro do Prazo", "11966665555",
                4L, "Coloração", "Retoque de Raiz", 30,
                105L, LocalDateTime.of(2026, 11, 25, 11, 0));

        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of(
                        vencendoHoje,
                        atraso14Dias,
                        mesmoAtrasoNomeZ,
                        mesmoAtrasoMesmoNomeIdMenor,
                        mesmoAtrasoMesmoNomeExato,
                        vencendoAmanha));

        List<RetornoPendenteResponse> resultado = retornoPendenteService.listarRetornosPendentes();

        assertEquals(5, resultado.size());

        // 1º: 14 dias de atraso, Mariana antes de Zuleika
        assertEquals(12L, resultado.get(0).clienteId());
        assertEquals("Mariana Oliveira", resultado.get(0).nome());
        assertEquals("(11) 99999-1234", resultado.get(0).telefone());
        assertEquals(LocalDate.of(2026, 11, 10), resultado.get(0).dataUltimoAtendimento());
        assertEquals(LocalDate.of(2026, 12, 10), resultado.get(0).dataPrevistaRetorno());
        assertEquals(14L, resultado.get(0).diasEmAtraso());

        // 2º: 14 dias de atraso, Zuleika
        assertEquals(15L, resultado.get(1).clienteId());
        assertEquals(14L, resultado.get(1).diasEmAtraso());

        // 3º–5º: vencendo hoje (diasEmAtraso = 0), desempate nome case-insensitive, natural e clienteId ASC
        assertEquals(9L, resultado.get(2).clienteId());
        assertEquals(0L, resultado.get(2).diasEmAtraso());
        assertEquals(19L, resultado.get(3).clienteId());
        assertEquals(0L, resultado.get(3).diasEmAtraso());
        assertEquals(11L, resultado.get(4).clienteId());
        assertEquals(0L, resultado.get(4).diasEmAtraso());
    }

    @Test
    void deveDeduplicarMesmoServicoEManterApenasConclusaoMaisRecenteMesmoForaDeOrdem() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        // Cliente 10: concluiu serviço 4 há 60 dias (vencido) e repetiu há 10 dias (no prazo) -> excluída
        RetornoPendenteCandidato antigaVencidaC10 = new RetornoPendenteCandidato(
                10L, "Beatriz Lima", "11900001111",
                4L, "Coloração", "Retoque de Raiz", 30,
                201L, LocalDateTime.of(2026, 10, 25, 10, 0));
        RetornoPendenteCandidato recenteNoPrazoC10 = new RetornoPendenteCandidato(
                10L, "Beatriz Lima", "11900001111",
                4L, "Coloração", "Retoque de Raiz", 30,
                202L, LocalDateTime.of(2026, 12, 14, 10, 0));

        // Cliente 20: duas conclusões vencidas do mesmo serviço -> mantém a mais recente
        RetornoPendenteCandidato maisAntigaC20 = new RetornoPendenteCandidato(
                20L, "Fernanda Rocha", "11922223333",
                5L, "Hidratação", "Reconstrução", 20,
                203L, LocalDateTime.of(2026, 10, 1, 9, 0));
        RetornoPendenteCandidato maisRecenteVencidaC20 = new RetornoPendenteCandidato(
                20L, "Fernanda Rocha", "11922223333",
                5L, "Hidratação", "Reconstrução", 20,
                204L, LocalDateTime.of(2026, 11, 20, 14, 0));

        // Entregues deliberadamente fora de ordem para provar robustez da deduplicação
        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of(
                        antigaVencidaC10,
                        recenteNoPrazoC10,
                        maisAntigaC20,
                        maisRecenteVencidaC20));

        List<RetornoPendenteResponse> resultado = retornoPendenteService.listarRetornosPendentes();

        assertEquals(1, resultado.size());
        assertEquals(20L, resultado.get(0).clienteId());
        assertEquals(LocalDate.of(2026, 11, 20), resultado.get(0).dataUltimoAtendimento());
        assertEquals(LocalDate.of(2026, 12, 10), resultado.get(0).dataPrevistaRetorno());
        assertEquals(14L, resultado.get(0).diasEmAtraso());
    }

    @Test
    void deveConsolidarNoMaximoUmAlertaPorClienteComDesempateDeterministico() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        // Cliente 30: serviço 2 (previsão 2026-12-10, 14 dias atraso) vs serviço 1 (previsão 2026-12-01, 23 dias atraso) -> vence serviço 1
        RetornoPendenteCandidato c30ServicoMenosUrgente = new RetornoPendenteCandidato(
                30L, "Laura Dias", "11933334444",
                2L, "Corte", "Corte", 30,
                301L, LocalDateTime.of(2026, 11, 10, 10, 0));
        RetornoPendenteCandidato c30ServicoMaisUrgente = new RetornoPendenteCandidato(
                30L, "Laura Dias", "11933334444",
                1L, "Coloração", "Retoque", 30,
                302L, LocalDateTime.of(2026, 11, 1, 10, 0));

        // Cliente 40: mesma dataPrevistaRetorno (2026-12-10) -> vence dataUltimoAtendimento mais recente (serviço 8)
        RetornoPendenteCandidato c40UltimoMaisAntigo = new RetornoPendenteCandidato(
                40L, "Paula Martins", "11944445555",
                3L, "Progressiva", "Alinhamento", 60,
                303L, LocalDateTime.of(2026, 10, 11, 10, 0));
        RetornoPendenteCandidato c40UltimoMaisRecente = new RetornoPendenteCandidato(
                40L, "Paula Martins", "11944445555",
                8L, "Coloração", "Tonalização", 20,
                304L, LocalDateTime.of(2026, 11, 20, 10, 0));

        // Cliente 50: mesma dataPrevistaRetorno e mesmo dataUltimoAtendimento -> vence menor servicoId (6 vs 9)
        RetornoPendenteCandidato c50ServicoIdMaior = new RetornoPendenteCandidato(
                50L, "Sofia Nunes", "11955556666",
                9L, "Tratamento", "Botox", 30,
                305L, LocalDateTime.of(2026, 11, 10, 10, 0));
        RetornoPendenteCandidato c50ServicoIdMenor = new RetornoPendenteCandidato(
                50L, "Sofia Nunes", "11955556666",
                6L, "Corte", "Franja", 30,
                306L, LocalDateTime.of(2026, 11, 10, 10, 0));

        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of(
                        c30ServicoMenosUrgente,
                        c30ServicoMaisUrgente,
                        c40UltimoMaisAntigo,
                        c40UltimoMaisRecente,
                        c50ServicoIdMaior,
                        c50ServicoIdMenor));

        List<RetornoPendenteResponse> resultado = retornoPendenteService.listarRetornosPendentes();

        assertEquals(3, resultado.size());

        assertEquals(30L, resultado.get(0).clienteId());
        assertEquals(1L, resultado.get(0).servicoId());
        assertEquals(23L, resultado.get(0).diasEmAtraso());

        assertEquals(40L, resultado.get(1).clienteId());
        assertEquals(8L, resultado.get(1).servicoId());
        assertEquals(14L, resultado.get(1).diasEmAtraso());

        assertEquals(50L, resultado.get(2).clienteId());
        assertEquals(6L, resultado.get(2).servicoId());
        assertEquals(14L, resultado.get(2).diasEmAtraso());
    }

    @Test
    void devePropagarUsuarioAutenticadoERetornarListaVaziaQuandoSemPendencias() {
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(2L);
        when(atendimentoRepository.findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of());

        List<RetornoPendenteResponse> resultado = retornoPendenteService.listarRetornosPendentes();

        assertTrue(resultado.isEmpty());
        verify(atendimentoRepository).findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE);
    }

    @Test
    void deveIsolarEscopoEntreCabeleireiraAECabeleireiraB() {
        RetornoPendenteCandidato pendenteA = new RetornoPendenteCandidato(
                10L, "Cliente Exclusiva A", "11999990001",
                4L, "Coloração", "Retoque de Raiz", 30,
                401L, LocalDateTime.of(2026, 11, 1, 10, 0));

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of(pendenteA));

        List<RetornoPendenteResponse> resultadoA = retornoPendenteService.listarRetornosPendentes();
        assertEquals(1, resultadoA.size());
        assertEquals(10L, resultadoA.get(0).clienteId());

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(2L);
        when(atendimentoRepository.findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE))
                .thenReturn(List.of());

        List<RetornoPendenteResponse> resultadoB = retornoPendenteService.listarRetornosPendentes();
        assertTrue(resultadoB.isEmpty());

        verify(atendimentoRepository).findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE);
        verify(atendimentoRepository).findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, INICIO_DE_HOJE);
    }
}
