package com.br.lfp.jujubas.cliente.repository;

import com.br.lfp.jujubas.cliente.entity.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Repositório de clientes com isolamento obrigatório por cabeleireira proprietária.
 */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    List<Cliente> findAllByUsuarioId(Long usuarioId);

    Optional<Cliente> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByIdAndUsuarioId(Long id, Long usuarioId);

    void deleteByIdAndUsuarioId(Long id, Long usuarioId);

    @Query("""
            SELECT c FROM Cliente c
            WHERE c.usuario.id = :usuarioId
              AND c.ativo = true
            ORDER BY LOWER(c.nome) ASC, c.id ASC
            """)
    List<Cliente> findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT c FROM Cliente c
            WHERE c.usuario.id = :usuarioId
              AND c.ativo = true
              AND (LOWER(c.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
                   OR LOWER(c.telefone) LIKE LOWER(CONCAT('%', :termo, '%')))
            ORDER BY LOWER(c.nome) ASC, c.id ASC
            """)
    List<Cliente> buscarAtivasPorUsuarioETermo(
            @Param("usuarioId") Long usuarioId,
            @Param("termo") String termo);

    Optional<Cliente> findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId);
}
