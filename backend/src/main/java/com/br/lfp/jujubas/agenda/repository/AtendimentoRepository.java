package com.br.lfp.jujubas.agenda.repository;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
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

    @Query("""
            SELECT a FROM Atendimento a
            JOIN FETCH a.cliente
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
            ORDER BY a.dataHora ASC, a.id ASC
            """)
    List<Atendimento> findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(@Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT a FROM Atendimento a
            JOIN FETCH a.cliente
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
              AND a.dataHora >= :inicioInclusivo
              AND a.dataHora < :fimExclusivo
            ORDER BY a.dataHora ASC, a.id ASC
            """)
    List<Atendimento> findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
            @Param("usuarioId") Long usuarioId,
            @Param("inicioInclusivo") LocalDateTime inicioInclusivo,
            @Param("fimExclusivo") LocalDateTime fimExclusivo);

    @Query("""
            SELECT a FROM Atendimento a
            JOIN FETCH a.cliente
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.id = :id
              AND a.usuario.id = :usuarioId
            """)
    Optional<Atendimento> findWithDetalhesByIdAndUsuarioId(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT DISTINCT a FROM Atendimento a
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
              AND a.cliente.id = :clienteId
            ORDER BY a.dataHora DESC, a.id DESC
            """)
    List<Atendimento> findHistoricoWithItensByClienteIdAndUsuarioId(
            @Param("clienteId") Long clienteId,
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT DISTINCT a FROM Atendimento a
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
              AND a.cliente.id = :clienteId
              AND a.status = :status
            ORDER BY a.dataHora DESC, a.id DESC
            """)
    List<Atendimento> findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
            @Param("clienteId") Long clienteId,
            @Param("usuarioId") Long usuarioId,
            @Param("status") StatusAtendimento status);

    @Query("""
            SELECT DISTINCT a FROM Atendimento a
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
              AND a.cliente.id = :clienteId
              AND a.anotacoesTecnicas IS NOT NULL
              AND TRIM(a.anotacoesTecnicas) <> ''
            ORDER BY a.dataHora DESC, a.id DESC
            """)
    List<Atendimento> findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(
            @Param("clienteId") Long clienteId,
            @Param("usuarioId") Long usuarioId);

    @Query("""
            SELECT DISTINCT a FROM Atendimento a
            LEFT JOIN FETCH a.itens i
            LEFT JOIN FETCH i.servico
            WHERE a.usuario.id = :usuarioId
              AND a.cliente.id = :clienteId
              AND a.status = :status
              AND a.anotacoesTecnicas IS NOT NULL
              AND TRIM(a.anotacoesTecnicas) <> ''
            ORDER BY a.dataHora DESC, a.id DESC
            """)
    List<Atendimento> findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
            @Param("clienteId") Long clienteId,
            @Param("usuarioId") Long usuarioId,
            @Param("status") StatusAtendimento status);

    @Query("""
            SELECT new com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato(
                c.id, c.nome, c.telefone,
                s.id, s.categoria, s.nomeVariacao, s.diasRecorrencia,
                a.id, a.dataHora
            )
            FROM Atendimento a
            JOIN a.cliente c
            JOIN a.itens i
            JOIN i.servico s
            WHERE a.usuario.id = :usuarioId
              AND c.usuario.id = :usuarioId
              AND c.ativo = true
              AND s.usuario.id = :usuarioId
              AND a.status = :statusConcluido
              AND s.diasRecorrencia IS NOT NULL
              AND s.diasRecorrencia > 0
              AND NOT EXISTS (
                  SELECT 1 FROM Atendimento futuro
                  WHERE futuro.usuario.id = :usuarioId
                    AND futuro.cliente.id = c.id
                    AND futuro.status = :statusAgendado
                    AND futuro.dataHora >= :inicioDeHoje
              )
            ORDER BY a.dataHora DESC, a.id DESC
            """)
    List<RetornoPendenteCandidato> findCandidatosRetornoPendente(
            @Param("usuarioId") Long usuarioId,
            @Param("statusConcluido") StatusAtendimento statusConcluido,
            @Param("statusAgendado") StatusAtendimento statusAgendado,
            @Param("inicioDeHoje") LocalDateTime inicioDeHoje);

    @Query("""
            SELECT new com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo(
                COUNT(a),
                SUM(a.valorTotal)
            )
            FROM Atendimento a
            WHERE a.usuario.id = :usuarioId
              AND a.status = :statusConcluido
              AND a.dataHora >= :inicioInclusivo
              AND a.dataHora < :fimExclusivo
            """)
    FaturamentoConcluidoResumo summarizeConcluidosByUsuarioIdAndPeriodo(
            @Param("usuarioId") Long usuarioId,
            @Param("statusConcluido") StatusAtendimento statusConcluido,
            @Param("inicioInclusivo") LocalDateTime inicioInclusivo,
            @Param("fimExclusivo") LocalDateTime fimExclusivo);
}
