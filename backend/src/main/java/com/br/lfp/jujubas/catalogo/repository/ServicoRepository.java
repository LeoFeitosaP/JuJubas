package com.br.lfp.jujubas.catalogo.repository;

import com.br.lfp.jujubas.catalogo.entity.Servico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Repositório de serviços do catálogo com isolamento obrigatório por cabeleireira proprietária.
 */
public interface ServicoRepository extends JpaRepository<Servico, Long> {

    List<Servico> findAllByUsuarioId(Long usuarioId);

    Optional<Servico> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByIdAndUsuarioId(Long id, Long usuarioId);

    void deleteByIdAndUsuarioId(Long id, Long usuarioId);

    @Query("""
            SELECT s FROM Servico s
            WHERE s.usuario.id = :usuarioId
              AND s.ativo = true
            ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC
            """)
    List<Servico> findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT s FROM Servico s
            WHERE s.usuario.id = :usuarioId
              AND s.ativo = true
              AND LOWER(s.categoria) = LOWER(:categoria)
            ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC
            """)
    List<Servico> findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") String categoria);

    @Query("""
            SELECT s FROM Servico s
            WHERE s.usuario.id = :usuarioId
              AND s.ativo = true
              AND LOWER(s.nomeVariacao) LIKE LOWER(CONCAT('%', :busca, '%'))
            ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC
            """)
    List<Servico> buscarAtivosPorUsuarioENomeVariacao(
            @Param("usuarioId") Long usuarioId,
            @Param("busca") String busca);

    @Query("""
            SELECT s FROM Servico s
            WHERE s.usuario.id = :usuarioId
              AND s.ativo = true
              AND LOWER(s.categoria) = LOWER(:categoria)
              AND LOWER(s.nomeVariacao) LIKE LOWER(CONCAT('%', :busca, '%'))
            ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC
            """)
    List<Servico> buscarAtivosPorUsuarioCategoriaENomeVariacao(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") String categoria,
            @Param("busca") String busca);

    Optional<Servico> findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId);
}
