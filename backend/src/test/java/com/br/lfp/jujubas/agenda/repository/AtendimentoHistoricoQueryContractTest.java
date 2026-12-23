package com.br.lfp.jujubas.agenda.repository;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação de contrato das queries JPQL consolidadas anti-N+1 do histórico
 * de ficha técnica por cliente em {@link AtendimentoRepository} (card [S3-04]).
 */
class AtendimentoHistoricoQueryContractTest {

    private static String normalizeQuery(Method method) {
        Query query = method.getAnnotation(Query.class);
        assertNotNull(query, method.getName() + " deve possuir anotação @Query");
        return query.value().replaceAll("\\s+", " ").trim();
    }

    private static void assertBaseHistoricoContract(String jpql, String methodName) {
        assertTrue(jpql.contains("SELECT DISTINCT a FROM Atendimento a"),
                methodName + " deve usar DISTINCT para deduplicar o join de itens");
        assertTrue(jpql.contains("LEFT JOIN FETCH a.itens i"),
                methodName + " deve carregar itens com LEFT JOIN FETCH (anti-N+1)");
        assertTrue(jpql.contains("LEFT JOIN FETCH i.servico"),
                methodName + " deve carregar serviço de cada item com LEFT JOIN FETCH (anti-N+1)");
        assertTrue(jpql.contains("a.usuario.id = :usuarioId"),
                methodName + " deve filtrar explicitamente por usuarioId (defesa em profundidade)");
        assertTrue(jpql.contains("a.cliente.id = :clienteId"),
                methodName + " deve filtrar explicitamente por clienteId");
        assertTrue(jpql.contains("ORDER BY a.dataHora DESC, a.id DESC"),
                methodName + " deve ordenar por dataHora DESC com desempate determinístico por id DESC");
    }

    @Test
    void deveValidarQueryHistoricoCompletoSemFiltros() throws NoSuchMethodException {
        Method method = AtendimentoRepository.class.getMethod(
                "findHistoricoWithItensByClienteIdAndUsuarioId", Long.class, Long.class);
        assertBaseHistoricoContract(normalizeQuery(method), method.getName());
    }

    @Test
    void deveValidarQueriesFiltradasPorStatusEAnotacoes() throws NoSuchMethodException {
        Method porStatus = AtendimentoRepository.class.getMethod(
                "findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus",
                Long.class, Long.class, StatusAtendimento.class);
        String jpqlStatus = normalizeQuery(porStatus);
        assertBaseHistoricoContract(jpqlStatus, porStatus.getName());
        assertTrue(jpqlStatus.contains("a.status = :status"));

        Method comAnotacoes = AtendimentoRepository.class.getMethod(
                "findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId",
                Long.class, Long.class);
        String jpqlAnotacoes = normalizeQuery(comAnotacoes);
        assertBaseHistoricoContract(jpqlAnotacoes, comAnotacoes.getName());
        assertTrue(jpqlAnotacoes.contains("a.anotacoesTecnicas IS NOT NULL"));
        assertTrue(jpqlAnotacoes.contains("TRIM(a.anotacoesTecnicas) <> ''"));

        Method combinado = AtendimentoRepository.class.getMethod(
                "findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus",
                Long.class, Long.class, StatusAtendimento.class);
        String jpqlCombinado = normalizeQuery(combinado);
        assertBaseHistoricoContract(jpqlCombinado, combinado.getName());
        assertTrue(jpqlCombinado.contains("a.status = :status"));
        assertTrue(jpqlCombinado.contains("a.anotacoesTecnicas IS NOT NULL"));
        assertTrue(jpqlCombinado.contains("TRIM(a.anotacoesTecnicas) <> ''"));
    }
}
