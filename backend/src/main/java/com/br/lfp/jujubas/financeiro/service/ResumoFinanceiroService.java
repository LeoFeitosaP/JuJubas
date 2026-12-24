package com.br.lfp.jujubas.financeiro.service;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.financeiro.dto.ResumoFinanceiroResponse;
import com.br.lfp.jujubas.financeiro.exception.InvalidResumoFinanceiroFilterException;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Regras de negócio para consolidação do resumo financeiro por período (60% salão / 40% profissional
 * e abatimento de despesas) com isolamento estrito por cabeleireira autenticada.
 */
@Service
public class ResumoFinanceiroService {

    private static final BigDecimal ZERO_MONETARIO = new BigDecimal("0.00");
    private static final BigDecimal PERCENTUAL_SALAO = new BigDecimal("0.60");
    private static final BigDecimal PERCENTUAL_PROFISSIONAL = new BigDecimal("0.40");

    private final AtendimentoRepository atendimentoRepository;
    private final DespesaRepository despesaRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final Clock clock;

    @Autowired
    public ResumoFinanceiroService(
            AtendimentoRepository atendimentoRepository,
            DespesaRepository despesaRepository,
            AuthenticatedUserProvider authenticatedUserProvider) {
        this(atendimentoRepository, despesaRepository, authenticatedUserProvider, Clock.systemDefaultZone());
    }

    ResumoFinanceiroService(
            AtendimentoRepository atendimentoRepository,
            DespesaRepository despesaRepository,
            AuthenticatedUserProvider authenticatedUserProvider,
            Clock clock) {
        this.atendimentoRepository = atendimentoRepository;
        this.despesaRepository = despesaRepository;
        this.authenticatedUserProvider = authenticatedUserProvider;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ResumoFinanceiroResponse consultarResumo(LocalDate dataInicio, LocalDate dataFim) {
        if ((dataInicio != null) != (dataFim != null)) {
            throw new InvalidResumoFinanceiroFilterException(
                    "Informe ambos os parâmetros 'dataInicio' e 'dataFim' para filtrar por período.");
        }

        LocalDate inicioEfetivo;
        LocalDate fimEfetivo;
        if (dataInicio == null) {
            YearMonth mesCorrente = YearMonth.from(LocalDate.now(clock));
            inicioEfetivo = mesCorrente.atDay(1);
            fimEfetivo = mesCorrente.atEndOfMonth();
        } else {
            if (dataInicio.isAfter(dataFim)) {
                throw new InvalidResumoFinanceiroFilterException(
                        "Data inicial não pode ser posterior à data final.");
            }
            inicioEfetivo = dataInicio;
            fimEfetivo = dataFim;
        }

        Long usuarioId = authenticatedUserProvider.getCurrentUserId();

        FaturamentoConcluidoResumo faturamentoResumo = atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                usuarioId,
                StatusAtendimento.CONCLUIDO,
                inicioEfetivo.atStartOfDay(),
                fimEfetivo.plusDays(1).atStartOfDay());

        BigDecimal despesasBrutas = despesaRepository.sumValorByUsuarioIdAndPeriodo(
                usuarioId,
                inicioEfetivo,
                fimEfetivo);

        long quantidade = (faturamentoResumo != null && faturamentoResumo.quantidadeAtendimentosConcluidos() != null)
                ? faturamentoResumo.quantidadeAtendimentosConcluidos()
                : 0L;
        BigDecimal faturamentoBruto = normalizarMonetario(
                faturamentoResumo != null ? faturamentoResumo.faturamentoBruto() : null);
        BigDecimal valorSalao = faturamentoBruto.multiply(PERCENTUAL_SALAO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorProfissional = faturamentoBruto.multiply(PERCENTUAL_PROFISSIONAL).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalDespesas = normalizarMonetario(despesasBrutas);
        BigDecimal saldoLiquido = valorSalao.subtract(totalDespesas).setScale(2, RoundingMode.HALF_UP);

        return new ResumoFinanceiroResponse(
                inicioEfetivo,
                fimEfetivo,
                quantidade,
                faturamentoBruto,
                valorSalao,
                valorProfissional,
                totalDespesas,
                saldoLiquido);
    }

    private static BigDecimal normalizarMonetario(BigDecimal valor) {
        return valor == null ? ZERO_MONETARIO : valor.setScale(2, RoundingMode.HALF_UP);
    }
}
