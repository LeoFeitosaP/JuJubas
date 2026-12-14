package com.br.lfp.jujubas.agenda.repository;

import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repositório de itens de atendimento com isolamento indireto via atendimento.usuario.id.
 */
public interface ItemAtendimentoRepository extends JpaRepository<ItemAtendimento, Long> {

    List<ItemAtendimento> findAllByAtendimentoIdAndAtendimentoUsuarioId(Long atendimentoId, Long usuarioId);

    Optional<ItemAtendimento> findByIdAndAtendimentoUsuarioId(Long id, Long usuarioId);
}
