package com.br.lfp.jujubas.cliente.service;

import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.cliente.dto.AniversarianteResponse;
import com.br.lfp.jujubas.cliente.exception.InvalidAniversariantePeriodoException;
import com.br.lfp.jujubas.cliente.repository.AniversarianteCandidato;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Testes unitários determinísticos de {@link AniversarianteService} com {@link Clock#fixed}
 * cobrindo US1, US2 e US3 (card [S4-02]).
 */
@ExtendWith(MockitoExtension.class)
class AniversarianteServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private AniversarianteService serviceComData(LocalDate dataFixa) {
        Instant instant = dataFixa.atTime(10, 0).atZone(ZONE).toInstant();
        return new AniversarianteService(clienteRepository, authenticatedUserProvider, Clock.fixed(instant, ZONE));
    }

    @Test
    void deveMarcarMetodoComoTransactionalReadOnly() throws NoSuchMethodException {
        Method method = AniversarianteService.class.getMethod("listarAniversariantes", String.class);
        Transactional tx = method.getAnnotation(Transactional.class);
        assertNotNull(tx, "listarAniversariantes deve possuir @Transactional");
        assertTrue(tx.readOnly(), "listarAniversariantes deve ser readOnly = true");
    }

    @Test
    void deveListarAniversariantesDoDiaIgnorandoAnoEOrdenandoComDesempate() {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 12, 24));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        AniversarianteCandidato zoe = new AniversarianteCandidato(
                30L, "Zoe Almeida", "(11) 93333-3333", LocalDate.of(1985, 12, 24));
        AniversarianteCandidato anaId20 = new AniversarianteCandidato(
                20L, "Ana Clara", "(11) 92222-2222", LocalDate.of(2001, 12, 24));
        AniversarianteCandidato anaId10 = new AniversarianteCandidato(
                10L, "ana clara", "(11) 91111-1111", LocalDate.of(1992, 12, 24));
        AniversarianteCandidato outroDia = new AniversarianteCandidato(
                40L, "Outras Datas", "(11) 94444-4444", LocalDate.of(1995, 12, 25));

        when(clienteRepository.findCandidatosAniversariantes(1L, 12, 24, 24, false, 12, 24))
                .thenReturn(List.of(zoe, anaId20, anaId10, outroDia));

        List<AniversarianteResponse> resultado = service.listarAniversariantes("DIA");

        assertEquals(3, resultado.size());
        assertEquals(20L, resultado.get(0).id());
        assertEquals("Ana Clara", resultado.get(0).nome());
        assertEquals("24/12", resultado.get(0).diaAniversario());
        assertTrue(resultado.get(0).aniversarioHoje());
        assertEquals(10L, resultado.get(1).id());
        assertEquals("ana clara", resultado.get(1).nome());
        assertEquals(30L, resultado.get(2).id());
    }

    @Test
    void deveAssumirDiaComoPadraoQuandoPeriodoOmitidoEAceitarMinusculas() {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 6, 15));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findCandidatosAniversariantes(1L, 6, 15, 15, false, 6, 15))
                .thenReturn(List.of(new AniversarianteCandidato(
                        1L, "Maria", "11999990000", LocalDate.of(1990, 6, 15))));

        List<AniversarianteResponse> padrao = service.listarAniversariantes(null);
        List<AniversarianteResponse> minuscula = service.listarAniversariantes("  dia ");

        assertEquals(1, padrao.size());
        assertEquals(1, minuscula.size());
        assertEquals("15/06", padrao.getFirst().diaAniversario());
        assertTrue(padrao.getFirst().aniversarioHoje());
    }

    @Test
    void deveListarSemanaNoMesmoMesExcluindoOntemEMaisDeSeteDias() {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 5, 10));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        when(clienteRepository.findCandidatosAniversariantes(1L, 5, 10, 16, false, 5, 16))
                .thenReturn(List.of(
                        new AniversarianteCandidato(5L, "Dia 16", "11900000005", LocalDate.of(1990, 5, 16)),
                        new AniversarianteCandidato(1L, "Hoje", "11900000001", LocalDate.of(1988, 5, 10)),
                        new AniversarianteCandidato(3L, "Dia 13", "11900000003", LocalDate.of(2000, 5, 13)),
                        new AniversarianteCandidato(8L, "Ontem", "11900000008", LocalDate.of(1991, 5, 9)),
                        new AniversarianteCandidato(9L, "Dia 17", "11900000009", LocalDate.of(1991, 5, 17))));

        List<AniversarianteResponse> resultado = service.listarAniversariantes("semana");

        assertEquals(3, resultado.size());
        assertEquals(1L, resultado.get(0).id());
        assertTrue(resultado.get(0).aniversarioHoje());
        assertEquals("10/05", resultado.get(0).diaAniversario());

        assertEquals(3L, resultado.get(1).id());
        assertFalse(resultado.get(1).aniversarioHoje());
        assertEquals("13/05", resultado.get(1).diaAniversario());

        assertEquals(5L, resultado.get(2).id());
        assertFalse(resultado.get(2).aniversarioHoje());
        assertEquals("16/05", resultado.get(2).diaAniversario());
    }

    @Test
    void deveTratarViradaDeAnoComOrdenacaoCronologicaRealDezembroAntesDeJaneiro() {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 12, 29));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        when(clienteRepository.findCandidatosAniversariantes(1L, 12, 29, 31, true, 1, 4))
                .thenReturn(List.of(
                        new AniversarianteCandidato(4L, "Beatriz Janeiro 04", "11900000004", LocalDate.of(1999, 1, 4)),
                        new AniversarianteCandidato(3L, "Carla Janeiro 01", "11900000003", LocalDate.of(1994, 1, 1)),
                        new AniversarianteCandidato(2L, "Juliana Dezembro 31", "11900000002", LocalDate.of(1988, 12, 31)),
                        new AniversarianteCandidato(1L, "Camila Dezembro 29", "11900000001", LocalDate.of(1990, 12, 29))));

        List<AniversarianteResponse> resultado = service.listarAniversariantes("SEMANA");

        assertEquals(4, resultado.size());
        assertEquals(List.of("29/12", "31/12", "01/01", "04/01"),
                resultado.stream().map(AniversarianteResponse::diaAniversario).toList());
        assertTrue(resultado.get(0).aniversarioHoje());
        assertFalse(resultado.get(1).aniversarioHoje());
        assertFalse(resultado.get(2).aniversarioHoje());
        assertFalse(resultado.get(3).aniversarioHoje());
    }

    @Test
    void deveTratarViradaDeMesDe30E31Dias() {
        AniversarianteService serviceAbril = serviceComData(LocalDate.of(2026, 4, 28));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findCandidatosAniversariantes(1L, 4, 28, 30, true, 5, 4))
                .thenReturn(List.of(
                        new AniversarianteCandidato(2L, "Maio 02", "11900000002", LocalDate.of(1993, 5, 2)),
                        new AniversarianteCandidato(1L, "Abril 30", "11900000001", LocalDate.of(1991, 4, 30))));

        List<AniversarianteResponse> abril = serviceAbril.listarAniversariantes("SEMANA");
        assertEquals(List.of("30/04", "02/05"),
                abril.stream().map(AniversarianteResponse::diaAniversario).toList());

        AniversarianteService serviceJaneiro = serviceComData(LocalDate.of(2026, 1, 29));
        when(clienteRepository.findCandidatosAniversariantes(1L, 1, 29, 31, true, 2, 4))
                .thenReturn(List.of(
                        new AniversarianteCandidato(4L, "Fev 03", "11900000004", LocalDate.of(1995, 2, 3)),
                        new AniversarianteCandidato(3L, "Jan 31", "11900000003", LocalDate.of(1987, 1, 31))));

        List<AniversarianteResponse> janeiro = serviceJaneiro.listarAniversariantes("SEMANA");
        assertEquals(List.of("31/01", "03/02"),
                janeiro.stream().map(AniversarianteResponse::diaAniversario).toList());
    }

    @Test
    void deveTratar29DeFevereiroEmAnoBissextoENaoBissextoSemErro() {
        AniversarianteCandidato nascida29Fev = new AniversarianteCandidato(
                77L, "Bissexta", "11977777777", LocalDate.of(1996, 2, 29));
        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);

        // Ano bissexto (2028) — SEMANA inclui 29/02
        AniversarianteService service2028Semana = serviceComData(LocalDate.of(2028, 2, 26));
        when(clienteRepository.findCandidatosAniversariantes(1L, 2, 26, 29, true, 3, 3))
                .thenReturn(List.of(nascida29Fev));
        List<AniversarianteResponse> res2028Semana = service2028Semana.listarAniversariantes("SEMANA");
        assertEquals(1, res2028Semana.size());
        assertEquals("29/02", res2028Semana.getFirst().diaAniversario());
        assertFalse(res2028Semana.getFirst().aniversarioHoje());

        // Ano bissexto (2028) — DIA 29/02 inclui com aniversarioHoje = true
        AniversarianteService service2028Dia = serviceComData(LocalDate.of(2028, 2, 29));
        when(clienteRepository.findCandidatosAniversariantes(1L, 2, 29, 29, false, 2, 29))
                .thenReturn(List.of(nascida29Fev));
        List<AniversarianteResponse> res2028Dia = service2028Dia.listarAniversariantes("DIA");
        assertEquals(1, res2028Dia.size());
        assertTrue(res2028Dia.getFirst().aniversarioHoje());

        // Ano não bissexto (2026) — exclui 29/02 com segurança sem erro
        AniversarianteService service2026 = serviceComData(LocalDate.of(2026, 2, 26));
        when(clienteRepository.findCandidatosAniversariantes(1L, 2, 26, 28, true, 3, 4))
                .thenReturn(List.of(nascida29Fev));
        List<AniversarianteResponse> res2026 = service2026.listarAniversariantes("SEMANA");
        assertTrue(res2026.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "MES", "ANO", "HOJE", "INVALIDO" })
    void deveLancarExcecaoParaPeriodoInvalidoOuEmBrancoSemConsultarRepositorio(String periodoInvalido) {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 12, 24));

        assertThrows(InvalidAniversariantePeriodoException.class,
                () -> service.listarAniversariantes(periodoInvalido));
        verifyNoInteractions(authenticatedUserProvider, clienteRepository);
    }

    @Test
    void deveIgnorarSilenciosamenteDataNascimentoNulaEIsolarPorCabeleireira() {
        AniversarianteService service = serviceComData(LocalDate.of(2026, 12, 24));

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(1L);
        when(clienteRepository.findCandidatosAniversariantes(1L, 12, 24, 24, false, 12, 24))
                .thenReturn(List.of(
                        new AniversarianteCandidato(1L, "Sem Data", "11900000001", null),
                        new AniversarianteCandidato(2L, "Aniversariante A", "11900000002", LocalDate.of(1990, 12, 24))));

        List<AniversarianteResponse> resultadoA = service.listarAniversariantes("DIA");
        assertEquals(1, resultadoA.size());
        assertEquals(2L, resultadoA.getFirst().id());

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(2L);
        when(clienteRepository.findCandidatosAniversariantes(2L, 12, 24, 24, false, 12, 24))
                .thenReturn(List.of());

        List<AniversarianteResponse> resultadoB = service.listarAniversariantes("DIA");
        assertTrue(resultadoB.isEmpty());

        verify(clienteRepository).findCandidatosAniversariantes(1L, 12, 24, 24, false, 12, 24);
        verify(clienteRepository).findCandidatosAniversariantes(2L, 12, 24, 24, false, 12, 24);
    }
}
