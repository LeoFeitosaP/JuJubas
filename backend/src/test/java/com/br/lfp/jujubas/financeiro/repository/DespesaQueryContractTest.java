package com.br.lfp.jujubas.financeiro.repository;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validação de contrato estrutural das queries JPQL tipadas e métodos legados de {@link DespesaRepository} (card [S4-03]).
 */
class DespesaQueryContractTest {

    private static String normalizeQuery(Method method) {
        Query query = method.getAnnotation(Query.class);
        assertNotNull(query, method.getName() + " deve possuir anotação @Query");
        return query.value().replaceAll("\\s+", " ").trim();
    }

    @Test
    void devePreservarOsQuatroMetodosLegadosDeIsolamento() throws NoSuchMethodException {
        assertNotNull(DespesaRepository.class.getMethod("findAllByUsuarioId", Long.class));
        assertNotNull(DespesaRepository.class.getMethod("findByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(DespesaRepository.class.getMethod("existsByIdAndUsuarioId", Long.class, Long.class));
        assertNotNull(DespesaRepository.class.getMethod("deleteByIdAndUsuarioId", Long.class, Long.class));
    }

    @Test
    void deveAuditarIsolamentoPorUsuarioOrdenacaoESegurancaPostgreSqlEmTodasAsQueries() {
        List<Method> queryMethods = Arrays.stream(DespesaRepository.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Query.class))
                .toList();

        assertEquals(9, queryMethods.size(), "DespesaRepository deve declarar exatamente 9 métodos @Query (8 listagens + 1 agregação)");

        long listingQueries = 0;
        for (Method method : queryMethods) {
            String jpql = normalizeQuery(method);
            assertTrue(jpql.contains("d.usuario.id = :usuarioId"),
                    method.getName() + " deve filtrar explicitamente por d.usuario.id = :usuarioId");
            if (method.getName().startsWith("findAll")) {
                listingQueries++;
                assertTrue(jpql.contains("ORDER BY d.data DESC, d.id DESC"),
                        method.getName() + " deve ordenar por d.data DESC, d.id DESC");
            }
            assertFalse(jpql.toUpperCase().contains("IS NULL"),
                    method.getName() + " não deve usar parâmetros opcionais IS NULL (incompatibilidade de tipagem no PostgreSQL)");
        }
        assertEquals(8L, listingQueries, "DespesaRepository deve manter exatamente 8 listagens findAll*");
    }

    @Test
    void deveValidarClausulasDePeriodoECategoriaEmCadaCombinacao() throws NoSuchMethodException {
        String semFiltro = normalizeQuery(
                DespesaRepository.class.getMethod("findAllByUsuarioIdOrderByDataDesc", Long.class));
        assertFalse(semFiltro.contains(":inicio"));
        assertFalse(semFiltro.contains(":fim"));
        assertFalse(semFiltro.contains(":categoria"));

        String soInicio = normalizeQuery(
                DespesaRepository.class.getMethod("findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc",
                        Long.class, LocalDate.class));
        assertTrue(soInicio.contains("d.data >= :inicio"));
        assertFalse(soInicio.contains(":fim"));
        assertFalse(soInicio.contains(":categoria"));

        String soFim = normalizeQuery(
                DespesaRepository.class.getMethod("findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc",
                        Long.class, LocalDate.class));
        assertFalse(soFim.contains(":inicio"));
        assertTrue(soFim.contains("d.data <= :fim"));
        assertFalse(soFim.contains(":categoria"));

        String periodo = normalizeQuery(
                DespesaRepository.class.getMethod("findAllByUsuarioIdAndPeriodoOrderByDataDesc",
                        Long.class, LocalDate.class, LocalDate.class));
        assertTrue(periodo.contains("d.data >= :inicio"));
        assertTrue(periodo.contains("d.data <= :fim"));
        assertFalse(periodo.contains(":categoria"));

        String soCategoria = normalizeQuery(
                DespesaRepository.class.getMethod("findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc",
                        Long.class, String.class));
        assertTrue(soCategoria.contains("LOWER(d.categoria) = LOWER(:categoria)"));
        assertFalse(soCategoria.contains(":inicio"));
        assertFalse(soCategoria.contains(":fim"));

        String inicioECategoria = normalizeQuery(
                DespesaRepository.class.getMethod(
                        "findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc",
                        Long.class, LocalDate.class, String.class));
        assertTrue(inicioECategoria.contains("d.data >= :inicio"));
        assertTrue(inicioECategoria.contains("LOWER(d.categoria) = LOWER(:categoria)"));
        assertFalse(inicioECategoria.contains(":fim"));

        String fimECategoria = normalizeQuery(
                DespesaRepository.class.getMethod(
                        "findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc",
                        Long.class, LocalDate.class, String.class));
        assertTrue(fimECategoria.contains("d.data <= :fim"));
        assertTrue(fimECategoria.contains("LOWER(d.categoria) = LOWER(:categoria)"));
        assertFalse(fimECategoria.contains(":inicio"));

        String periodoECategoria = normalizeQuery(
                DespesaRepository.class.getMethod(
                        "findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc",
                        Long.class, LocalDate.class, LocalDate.class, String.class));
        assertTrue(periodoECategoria.contains("d.data >= :inicio"));
        assertTrue(periodoECategoria.contains("d.data <= :fim"));
        assertTrue(periodoECategoria.contains("LOWER(d.categoria) = LOWER(:categoria)"));
    }
}
