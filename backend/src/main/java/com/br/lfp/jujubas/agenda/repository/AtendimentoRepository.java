package com.br.lfp.jujubas.agenda.repository;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório de atendimentos com isolamento obrigatório por cabeleireira proprietária.
 */
public interface AtendimentoRepository extends JpaRepository<Atendimento, Long> {

    List<Atendimento> findAllByUsuarioId(Long usuarioId);

    Optional<Atendimento> findByIdAndUsuarioId(Long id, Long usuarioId);

    boolean existsByIdAndUsuarioId(Long id, Long usuarioId);

    void deleteByIdAndUsuarioId(Long id, Long usuarioId);
}
