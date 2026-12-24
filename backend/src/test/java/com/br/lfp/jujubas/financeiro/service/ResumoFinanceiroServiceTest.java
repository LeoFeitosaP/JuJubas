package com.br.lfp.jujubas.financeiro.service;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.financeiro.dto.ResumoFinanceiroResponse;
import com.br.lfp.jujubas.financeiro.exception.InvalidResumoFinanceiroFilterException;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResumoFinanceiroServiceTest {

    private static final Long USUARIO_ID = 1L;
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-24T15:00:00Z"), ZoneOffset.UTC);

    @Mock
    private AtendimentoRepository atendimentoRepository;

    @Mock
    private DespesaRepository despesaRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private ResumoFinanceiroService resumoFinanceiroService;

    @BeforeEach
    void setUp() {
        resumoFinanceiroService = new ResumoFinanceiroService(
                atendimentoRepository, despesaRepository, authenticatedUserProvider, FIXED_CLOCK);
    }

    @Test
    void deveCalcularResumoFinanceiroComDivisao6040ESaldoLiquidoExatos() {
        LocalDate inicio = LocalDate.of(2026, 12, 1);
        LocalDate fim = LocalDate.of(2026, 12, 31);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(4L, new BigDecimal("1000.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(new BigDecimal("180.50"));

        ResumoFinanceiroResponse response = resumoFinanceiroService.consultarResumo(inicio, fim);

        assertEquals(inicio, response.dataInicio());
        assertEquals(fim, response.dataFim());
        assertEquals(4L, response.quantidadeAtendimentosConcluidos());
        assertEquals(new BigDecimal("1000.00"), response.faturamentoBruto());
        assertEquals(new BigDecimal("600.00"), response.valorSalao());
        assertEquals(new BigDecimal("400.00"), response.valorProfissional());
        assertEquals(new BigDecimal("180.50"), response.totalDespesas());
        assertEquals(new BigDecimal("419.50"), response.saldoLiquido());
        assertEquals(2, response.faturamentoBruto().scale());
        assertEquals(2, response.valorSalao().scale());
        assertEquals(2, response.valorProfissional().scale());
        assertEquals(2, response.totalDespesas().scale());
        assertEquals(2, response.saldoLiquido().scale());
    }

    @ParameterizedTest
    @CsvSource({
            "0.01,   0.01,  0.00, 0.00,  0.01",
            "100.01, 60.01, 40.00, 0.00, 60.01",
            "100.02, 60.01, 40.01, 0.00, 60.01",
            "33.35,  20.01, 13.34, 5.00, 15.01"
    })
    void deveAplicarArredondamentoHalfUpEManterSoma6040IgualAoFaturamentoBruto(
            String bruto, String salaoEsperado, String profissionalEsperado, String despesas, String saldoEsperado) {
        LocalDate inicio = LocalDate.of(2026, 12, 10);
        LocalDate fim = LocalDate.of(2026, 12, 10);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(1L, new BigDecimal(bruto)));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(new BigDecimal(despesas));

        ResumoFinanceiroResponse response = resumoFinanceiroService.consultarResumo(inicio, fim);

        assertEquals(new BigDecimal(salaoEsperado), response.valorSalao());
        assertEquals(new BigDecimal(profissionalEsperado), response.valorProfissional());
        assertEquals(new BigDecimal(saldoEsperado), response.saldoLiquido());
        assertEquals(0, response.valorSalao().add(response.valorProfissional()).compareTo(response.faturamentoBruto()));
    }

    @Test
    void deveUsarStatusConcluidoEJanelaSemiabertaParaPeriodoDeUmUnicoDia() {
        LocalDate dia = LocalDate.of(2026, 12, 24);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(77L);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                77L, StatusAtendimento.CONCLUIDO, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(2L, new BigDecimal("250.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(77L, dia, dia))
                .thenReturn(new BigDecimal("50.00"));

        ResumoFinanceiroResponse response = resumoFinanceiroService.consultarResumo(dia, dia);

        verify(atendimentoRepository).summarizeConcluidosByUsuarioIdAndPeriodo(
                77L, StatusAtendimento.CONCLUIDO, dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
        verify(despesaRepository).sumValorByUsuarioIdAndPeriodo(77L, dia, dia);
        assertEquals(dia, response.dataInicio());
        assertEquals(dia, response.dataFim());
        assertEquals(new BigDecimal("100.00"), response.saldoLiquido());
    }

    @Test
    void deveAplicarMesCivilCorrenteDe30DiasQuandoAmbasAsDatasSaoOmitidas() {
        Clock clockNovembro = Clock.fixed(Instant.parse("2026-11-15T12:00:00Z"), ZoneOffset.UTC);
        ResumoFinanceiroService service = new ResumoFinanceiroService(
                atendimentoRepository, despesaRepository, authenticatedUserProvider, clockNovembro);

        LocalDate esperadoInicio = LocalDate.of(2026, 11, 1);
        LocalDate esperadoFim = LocalDate.of(2026, 11, 30);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, esperadoInicio.atStartOfDay(), esperadoFim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(1L, new BigDecimal("100.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, esperadoInicio, esperadoFim))
                .thenReturn(BigDecimal.ZERO);

        ResumoFinanceiroResponse response = service.consultarResumo(null, null);

        assertEquals(esperadoInicio, response.dataInicio());
        assertEquals(esperadoFim, response.dataFim());
        assertEquals(new BigDecimal("60.00"), response.saldoLiquido());
    }

    @Test
    void deveAplicarFevereiroEmAnoBissextoQuandoAmbasAsDatasSaoOmitidas() {
        Clock clockBissexto = Clock.fixed(Instant.parse("2028-02-10T09:00:00Z"), ZoneOffset.UTC);
        ResumoFinanceiroService service = new ResumoFinanceiroService(
                atendimentoRepository, despesaRepository, authenticatedUserProvider, clockBissexto);

        LocalDate esperadoInicio = LocalDate.of(2028, 2, 1);
        LocalDate esperadoFim = LocalDate.of(2028, 2, 29);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, esperadoInicio.atStartOfDay(), esperadoFim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(0L, null));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, esperadoInicio, esperadoFim))
                .thenReturn(null);

        ResumoFinanceiroResponse response = service.consultarResumo(null, null);

        assertEquals(esperadoInicio, response.dataInicio());
        assertEquals(esperadoFim, response.dataFim());
        assertEquals(new BigDecimal("0.00"), response.faturamentoBruto());
        assertEquals(new BigDecimal("0.00"), response.totalDespesas());
    }

    @Test
    void deveRejeitarIntervaloInvertidoSemConsultarRepositorios() {
        LocalDate inicio = LocalDate.of(2026, 12, 31);
        LocalDate fim = LocalDate.of(2026, 12, 1);

        assertThrows(InvalidResumoFinanceiroFilterException.class,
                () -> resumoFinanceiroService.consultarResumo(inicio, fim));
        verifyNoInteractions(atendimentoRepository, despesaRepository);
    }

    @Test
    void deveRejeitarApenasDataInicioOuApenasDataFimSemConsultarRepositorios() {
        assertThrows(InvalidResumoFinanceiroFilterException.class,
                () -> resumoFinanceiroService.consultarResumo(LocalDate.of(2026, 12, 1), null));
        assertThrows(InvalidResumoFinanceiroFilterException.class,
                () -> resumoFinanceiroService.consultarResumo(null, LocalDate.of(2026, 12, 31)));
        verifyNoInteractions(atendimentoRepository, despesaRepository);
    }

    @Test
    void deveRetornarZerosFormatadosQuandoNaoHouverMovimentacaoOuProjecaoForNula() {
        LocalDate inicio = LocalDate.of(2020, 1, 1);
        LocalDate fim = LocalDate.of(2020, 1, 31);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(null, null));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(null);

        ResumoFinanceiroResponse response = resumoFinanceiroService.consultarResumo(inicio, fim);

        assertEquals(0L, response.quantidadeAtendimentosConcluidos());
        assertNotNull(response.faturamentoBruto());
        assertNotNull(response.valorSalao());
        assertNotNull(response.valorProfissional());
        assertNotNull(response.totalDespesas());
        assertNotNull(response.saldoLiquido());
        assertEquals(new BigDecimal("0.00"), response.faturamentoBruto());
        assertEquals(new BigDecimal("0.00"), response.valorSalao());
        assertEquals(new BigDecimal("0.00"), response.valorProfissional());
        assertEquals(new BigDecimal("0.00"), response.totalDespesas());
        assertEquals(new BigDecimal("0.00"), response.saldoLiquido());

        // Projecao inteira nula
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(null);
        ResumoFinanceiroResponse responseProjecaoNula = resumoFinanceiroService.consultarResumo(inicio, fim);
        assertEquals(0L, responseProjecaoNula.quantidadeAtendimentosConcluidos());
        assertEquals(new BigDecimal("0.00"), responseProjecaoNula.faturamentoBruto());
    }

    @Test
    void deveContabilizarAtendimentosConcluidosComValorZero() {
        LocalDate inicio = LocalDate.of(2026, 12, 1);
        LocalDate fim = LocalDate.of(2026, 12, 31);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(3L, new BigDecimal("0.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(null);

        ResumoFinanceiroResponse response = resumoFinanceiroService.consultarResumo(inicio, fim);

        assertEquals(3L, response.quantidadeAtendimentosConcluidos());
        assertEquals(new BigDecimal("0.00"), response.faturamentoBruto());
        assertEquals(new BigDecimal("0.00"), response.valorSalao());
        assertEquals(new BigDecimal("0.00"), response.valorProfissional());
        assertEquals(new BigDecimal("0.00"), response.totalDespesas());
        assertEquals(new BigDecimal("0.00"), response.saldoLiquido());
    }

    @Test
    void devePreservarSaldoLiquidoNegativoQuandoSomenteDespesasOuDespesasMaioresQueSalao() {
        LocalDate inicio = LocalDate.of(2026, 11, 1);
        LocalDate fim = LocalDate.of(2026, 11, 30);

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(USUARIO_ID);
        // Caso 1: apenas despesas
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(0L, null));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(new BigDecimal("250.75"));

        ResumoFinanceiroResponse apenasDespesas = resumoFinanceiroService.consultarResumo(inicio, fim);
        assertEquals(new BigDecimal("0.00"), apenasDespesas.faturamentoBruto());
        assertEquals(new BigDecimal("250.75"), apenasDespesas.totalDespesas());
        assertEquals(new BigDecimal("-250.75"), apenasDespesas.saldoLiquido());

        // Caso 2: despesas maiores que parcela de 60% do salão
        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                USUARIO_ID, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(2L, new BigDecimal("500.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(USUARIO_ID, inicio, fim))
                .thenReturn(new BigDecimal("420.00"));

        ResumoFinanceiroResponse deficit = resumoFinanceiroService.consultarResumo(inicio, fim);
        assertEquals(new BigDecimal("300.00"), deficit.valorSalao());
        assertEquals(new BigDecimal("200.00"), deficit.valorProfissional());
        assertEquals(new BigDecimal("-120.00"), deficit.saldoLiquido());
    }
}
