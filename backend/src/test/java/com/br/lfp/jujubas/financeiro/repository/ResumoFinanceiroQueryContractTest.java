package com.br.lfp.jujubas.financeiro.repository;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação de contrato estrutural das queries JPQL agregadas e projeção de leitura do resumo financeiro (card [S4-04]).
 */
class ResumoFinanceiroQueryContractTest {

    private static String normalizeQuery(Method method) {
        Query query = method.getAnnotation(Query.class);
        assertNotNull(query, method.getName() + " deve possuir anotação @Query");
        return query.value().replaceAll("\\s+", " ").trim();
    }

    @Test
    void deveValidarProjecaoFaturamentoConcluidoResumoComTiposBoxed() throws NoSuchMethodException {
        Constructor<FaturamentoConcluidoResumo> constructor =
                FaturamentoConcluidoResumo.class.getConstructor(Long.class, BigDecimal.class);
        assertNotNull(constructor, "Construtor deve receber (Long, BigDecimal) para compatibilidade com COUNT/SUM");
    }

    @Test
    void deveValidarQueryAgregadaEmAtendimentoRepositoryComIsolamentoEStatusConcluido() throws NoSuchMethodException {
        Method method = AtendimentoRepository.class.getMethod(
                "summarizeConcluidosByUsuarioIdAndPeriodo",
                Long.class,
                StatusAtendimento.class,
                LocalDateTime.class,
                LocalDateTime.class);

        assertEquals(FaturamentoConcluidoResumo.class, method.getReturnType());

        String jpql = normalizeQuery(method);
        assertTrue(jpql.contains(
                "SELECT new com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo( COUNT(a), SUM(a.valorTotal) )"),
                "Deve usar projeção direta COUNT(a) e SUM(a.valorTotal)");
        assertTrue(jpql.contains("a.usuario.id = :usuarioId"),
                "Deve filtrar explicitamente por a.usuario.id = :usuarioId");
        assertTrue(jpql.contains("a.status = :statusConcluido"),
                "Deve filtrar explicitamente por a.status = :statusConcluido");
        assertTrue(jpql.contains("a.dataHora >= :inicioInclusivo"),
                "Deve aplicar limite inferior inclusivo");
        assertTrue(jpql.contains("a.dataHora < :fimExclusivo"),
                "Deve aplicar limite superior exclusivo (janela semiaberta)");
        assertFalse(jpql.toUpperCase().contains("COALESCE"),
                "Não deve usar COALESCE(..., 0) para evitar incompatibilidade de tipo no Hibernate/PostgreSQL");
        assertFalse(jpql.toUpperCase().contains("IS NULL"),
                "Não deve usar parâmetros opcionais IS NULL no PostgreSQL");
    }

    @Test
    void deveValidarQueryAgregadaEmDespesaRepositoryComIsolamentoELimitesInclusivos() throws NoSuchMethodException {
        Method method = DespesaRepository.class.getMethod(
                "sumValorByUsuarioIdAndPeriodo",
                Long.class,
                LocalDate.class,
                LocalDate.class);

        assertEquals(BigDecimal.class, method.getReturnType());

        String jpql = normalizeQuery(method);
        assertTrue(jpql.contains("SELECT SUM(d.valor)"),
                "Deve somar d.valor diretamente em BigDecimal");
        assertTrue(jpql.contains("d.usuario.id = :usuarioId"),
                "Deve filtrar explicitamente por d.usuario.id = :usuarioId");
        assertTrue(jpql.contains("d.data >= :inicio"),
                "Deve aplicar limite inferior inclusivo");
        assertTrue(jpql.contains("d.data <= :fim"),
                "Deve aplicar limite superior inclusivo");
        assertFalse(jpql.toUpperCase().contains("COALESCE"),
                "Não deve usar COALESCE(..., 0) no PostgreSQL");
        assertFalse(jpql.toUpperCase().contains("IS NULL"),
                "Não deve usar parâmetros opcionais IS NULL no PostgreSQL");
    }

    @Test
    void devePreservarMetodosLegadosEImpedirDependenciaCircularAgendaParaFinanceiro() throws NoSuchMethodException {
        // Métodos legados em AtendimentoRepository
        assertNotNull(AtendimentoRepository.class.getMethod("findAllByUsuarioId", Long.class));
        assertNotNull(AtendimentoRepository.class.getMethod("findByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(AtendimentoRepository.class.getMethod("existsByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(AtendimentoRepository.class.getMethod("deleteByIdAndUsuarioId", Long.class, Long.class));

        // Métodos legados em DespesaRepository
        assertNotNull(DespesaRepository.class.getMethod("findAllByUsuarioId", Long.class));
        assertNotNull(DespesaRepository.class.getMethod("findByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(DespesaRepository.class.getMethod("existsByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(DespesaRepository.class.getMethod("deleteByIdAndUsuarioId", Long.class, Long.class));

        // DAG acíclico: AtendimentoRepository não referencia nenhum tipo do pacote financeiro
        for (Method method : AtendimentoRepository.class.getDeclaredMethods()) {
            assertFalse(method.getReturnType().getName().contains(".financeiro."),
                    method.getName() + " não deve retornar tipo do módulo financeiro");
            assertTrue(Arrays.stream(method.getParameters())
                            .map(Parameter::getType)
                            .noneMatch(t -> t.getName().contains(".financeiro.")),
                    method.getName() + " não deve receber tipo do módulo financeiro");
        }
    }
}
