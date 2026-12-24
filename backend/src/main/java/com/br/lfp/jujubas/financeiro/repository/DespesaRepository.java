package com.br.lfp.jujubas.financeiro.repository;

import com.br.lfp.jujubas.financeiro.entity.Despesa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repositório de despesas com isolamento obrigatório por cabeleireira proprietária.
 */
public interface DespesaRepository extends JpaRepository<Despesa, Long> {

    List<Despesa> findAllByUsuarioId(Long usuarioId);

    Optional<Despesa> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByIdAndUsuarioId(Long id, Long usuarioId);

    void deleteByIdAndUsuarioId(Long id, Long usuarioId);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdOrderByDataDesc(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data >= :inicio
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data <= :fim
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("fim") LocalDate fim);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data >= :inicio
              AND d.data <= :fim
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndPeriodoOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND LOWER(d.categoria) = LOWER(:categoria)
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") String categoria);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data >= :inicio
              AND LOWER(d.categoria) = LOWER(:categoria)
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio,
            @Param("categoria") String categoria);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data <= :fim
              AND LOWER(d.categoria) = LOWER(:categoria)
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("fim") LocalDate fim,
            @Param("categoria") String categoria);

    @Query("""
            SELECT d FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data >= :inicio
              AND d.data <= :fim
              AND LOWER(d.categoria) = LOWER(:categoria)
            ORDER BY d.data DESC, d.id DESC
            """)
    List<Despesa> findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim,
            @Param("categoria") String categoria);

    @Query("""
            SELECT SUM(d.valor)
            FROM Despesa d
            WHERE d.usuario.id = :usuarioId
              AND d.data >= :inicio
              AND d.data <= :fim
            """)
    BigDecimal sumValorByUsuarioIdAndPeriodo(
            @Param("usuarioId") Long usuarioId,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);
}
