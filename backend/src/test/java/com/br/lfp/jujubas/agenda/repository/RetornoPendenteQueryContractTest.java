package com.br.lfp.jujubas.agenda.repository;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação de contrato da query JPQL consolidada anti-N+1 de Retornos Pendentes
 * em {@link AtendimentoRepository} (card [S4-01]).
 */
class RetornoPendenteQueryContractTest {

    private static String normalizeQuery(Method method) {
        Query query = method.getAnnotation(Query.class);
        assertNotNull(query, method.getName() + " deve possuir anotação @Query");
        return query.value().replaceAll("\\s+", " ").trim();
    }

    private static Method getMetodoCandidatos() throws NoSuchMethodException {
        return AtendimentoRepository.class.getMethod(
                "findCandidatosRetornoPendente",
                Long.class,
                StatusAtendimento.class,
                StatusAtendimento.class,
                LocalDateTime.class);
    }

    @Test
    void deveValidarProjecaoEFiltrosBaseDeElegibilidade() throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains(
                        "SELECT new com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato("),
                "Query deve projetar diretamente para RetornoPendenteCandidato");
        assertTrue(jpql.contains("a.status = :statusConcluido"),
                "Query deve considerar exclusivamente atendimentos CONCLUIDO");
        assertTrue(jpql.contains("s.diasRecorrencia IS NOT NULL"),
                "Query deve exigir diasRecorrencia definido");
        assertTrue(jpql.contains("s.diasRecorrencia > 0"),
                "Query deve exigir diasRecorrencia maior que zero");
        assertTrue(jpql.contains("c.ativo = true"),
                "Query deve incluir apenas clientes ativas");
        assertTrue(jpql.contains("ORDER BY a.dataHora DESC, a.id DESC"),
                "Query deve ordenar do atendimento mais recente para o mais antigo");
    }

    @Test
    void deveValidarSupressaoPorAgendamentoFuturoEPreservacaoDeServicoInativado()
            throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains("NOT EXISTS ("),
                "Query deve excluir clientes com agendamento futuro via NOT EXISTS");
        assertTrue(jpql.contains("futuro.cliente.id = c.id"),
                "Subconsulta NOT EXISTS deve correlacionar pela mesma cliente");
        assertTrue(jpql.contains("futuro.status = :statusAgendado"),
                "Subconsulta NOT EXISTS deve considerar status AGENDADO");
        assertTrue(jpql.contains("futuro.dataHora >= :inicioDeHoje"),
                "Subconsulta NOT EXISTS deve considerar agendamentos a partir do início de hoje");
        assertFalse(jpql.contains("s.ativo"),
                "Query não deve filtrar s.ativo para preservar retorno de serviços descontinuados");
    }

    @Test
    void deveValidarIsolamentoMultiTenantEmProfundidade() throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains("a.usuario.id = :usuarioId"),
                "Query deve filtrar explicitamente o usuarioId em Atendimento");
        assertTrue(jpql.contains("c.usuario.id = :usuarioId"),
                "Query deve filtrar explicitamente o usuarioId em Cliente");
        assertTrue(jpql.contains("s.usuario.id = :usuarioId"),
                "Query deve filtrar explicitamente o usuarioId em Servico");
        assertTrue(jpql.contains("futuro.usuario.id = :usuarioId"),
                "Subconsulta NOT EXISTS deve filtrar explicitamente o usuarioId em futuro");
    }
}
