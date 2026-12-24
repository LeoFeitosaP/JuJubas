package com.br.lfp.jujubas.cliente.repository;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação de contrato da query JPQL portável de Aniversariantes em {@link ClienteRepository} (card [S4-02]).
 */
class AniversarianteQueryContractTest {

    private static String normalizeQuery(Method method) {
        Query query = method.getAnnotation(Query.class);
        assertNotNull(query, method.getName() + " deve possuir anotação @Query");
        return query.value().replaceAll("\\s+", " ").trim();
    }

    private static Method getMetodoCandidatos() throws NoSuchMethodException {
        return ClienteRepository.class.getMethod(
                "findCandidatosAniversariantes",
                Long.class,
                int.class,
                int.class,
                int.class,
                boolean.class,
                int.class,
                int.class);
    }

    @Test
    void deveValidarProjecaoEExtracaoPortavelDeMesEDia() throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains(
                        "SELECT new com.br.lfp.jujubas.cliente.repository.AniversarianteCandidato("),
                "Query deve projetar diretamente para AniversarianteCandidato");
        assertTrue(jpql.contains("EXTRACT(MONTH FROM c.dataNascimento)"),
                "Query deve filtrar por mês usando EXTRACT(MONTH FROM c.dataNascimento)");
        assertTrue(jpql.contains("EXTRACT(DAY FROM c.dataNascimento)"),
                "Query deve filtrar por dia usando EXTRACT(DAY FROM c.dataNascimento)");
        assertTrue(jpql.contains("BETWEEN :diaInicio AND :diaFimMesInicio"),
                "Query deve filtrar intervalo no mês inicial");
    }

    @Test
    void deveValidarRamificacaoDeViradaDeMesEAno() throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains(":cruzaMes = true"),
                "Query deve possuir ramificação condicional para virada de mês/ano");
        assertTrue(jpql.contains("EXTRACT(MONTH FROM c.dataNascimento) = :mesFim"),
                "Ramificação de virada deve filtrar pelo mês final");
        assertTrue(jpql.contains("BETWEEN 1 AND :diaFim"),
                "Ramificação de virada deve filtrar do dia 1 até :diaFim");
    }

    @Test
    void deveValidarIsolamentoMultiTenantAtivoEDataNascimentoNaoNula() throws NoSuchMethodException {
        String jpql = normalizeQuery(getMetodoCandidatos());

        assertTrue(jpql.contains("c.usuario.id = :usuarioId"),
                "Query deve filtrar explicitamente pela cabeleireira proprietária");
        assertTrue(jpql.contains("c.ativo = true"),
                "Query deve incluir apenas clientes ativas");
        assertTrue(jpql.contains("c.dataNascimento IS NOT NULL"),
                "Query deve ignorar clientes sem data de nascimento");
    }
}
