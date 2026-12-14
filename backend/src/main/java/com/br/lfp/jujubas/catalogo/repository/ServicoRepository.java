package com.br.lfp.jujubas.catalogo.repository;

import com.br.lfp.jujubas.catalogo.entity.Servico;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
