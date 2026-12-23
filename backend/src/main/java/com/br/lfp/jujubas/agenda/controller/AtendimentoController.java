package com.br.lfp.jujubas.agenda.controller;

import com.br.lfp.jujubas.agenda.dto.AtendimentoRequest;
import com.br.lfp.jujubas.agenda.dto.AtendimentoResponse;
import com.br.lfp.jujubas.agenda.dto.AtualizarAnotacoesTecnicasRequest;
import com.br.lfp.jujubas.agenda.dto.ConcluirAtendimentoRequest;
import com.br.lfp.jujubas.agenda.service.AtendimentoService;
import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Endpoints REST do módulo de agenda (atendimentos) com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/atendimentos")
@RequiredArgsConstructor
@Tag(name = "Agenda (Atendimentos)",
        description = "Agendamento, listagem filtrada e detalhamento de atendimentos com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class AtendimentoController {

    private final AtendimentoService atendimentoService;

    @PostMapping
    @Operation(
            summary = "Agendar novo atendimento vinculado à cabeleireira autenticada",
            description = "Registra atomicamente o atendimento e múltiplos itens de serviço, preservando a fotografia "
                    + "do precoPraticado em cada item (opcional na entrada ou copiado do precoPadrao vigente) e "
                    + "calculando valorTotal exclusivamente no servidor.")
    @ApiResponses({
            @ApiResponse(responseCode = "201",
                    description = "Atendimento agendado com sucesso (sempre iniciado com status AGENDADO e valorTotal calculado no servidor)"),
            @ApiResponse(responseCode = "400",
                    description = "Dados inválidos, precoPraticado fora dos limites monetários ou payload malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "Cliente ou algum serviço informado não existe, está inativo ou pertence a outra cabeleireira (nenhum registro é gravado)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AtendimentoResponse> criar(@Valid @RequestBody AtendimentoRequest request) {
        AtendimentoResponse criado = atendimentoService.criar(request);
        return ResponseEntity.created(URI.create("/atendimentos/" + criado.id())).body(criado);
    }

    @GetMapping
    @Operation(summary = "Listar atendimentos da cabeleireira autenticada ordenados cronologicamente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista cronológica de atendimentos da cabeleireira autenticada"),
            @ApiResponse(responseCode = "400", description = "Parâmetros de data ou período inválidos ou conflitantes",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<AtendimentoResponse>> listar(
            @Parameter(description = "Data específica (YYYY-MM-DD) para visão diária")
            @RequestParam(name = "data", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @Parameter(description = "Data inicial inclusiva (YYYY-MM-DD) para filtro por período")
            @RequestParam(name = "inicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @Parameter(description = "Data final inclusiva (YYYY-MM-DD) para filtro por período")
            @RequestParam(name = "fim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return ResponseEntity.ok(atendimentoService.listar(data, inicio, fim));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhar atendimento por identificador")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dados completos do atendimento"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Atendimento inexistente ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AtendimentoResponse> buscarPorId(
            @Parameter(description = "Identificador numérico do atendimento")
            @PathVariable Long id) {
        return ResponseEntity.ok(atendimentoService.buscarPorId(id));
    }

    @PatchMapping("/{id}/concluir")
    @Operation(
            summary = "Concluir atendimento agendado pertencente à cabeleireira autenticada",
            description = "Transita o status de AGENDADO para CONCLUIDO preservando integralmente itens, precoPraticado e valorTotal. "
                    + "Aceita opcionalmente anotacoesTecnicas no corpo (compatível com o card [S3-04]): quando omitido ou null, "
                    + "eventuais anotações técnicas pré-existentes são preservadas; textos vazios ou apenas espaços limpam o campo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Atendimento concluído com sucesso (status CONCLUIDO)"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Atendimento inexistente ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Transição de status inválida (atendimento já está CONCLUIDO ou CANCELADO)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AtendimentoResponse> concluir(
            @Parameter(description = "Identificador numérico do atendimento")
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ConcluirAtendimentoRequest request) {
        return ResponseEntity.ok(atendimentoService.concluir(id, request));
    }

    @PatchMapping("/{id}/cancelar")
    @Operation(
            summary = "Cancelar atendimento agendado pertencente à cabeleireira autenticada",
            description = "Transita o status de AGENDADO para CANCELADO preservando integralmente itens, precoPraticado, valorTotal e dados pré-existentes.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Atendimento cancelado com sucesso (status CANCELADO)"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Atendimento inexistente ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Transição de status inválida (atendimento já está CONCLUIDO ou CANCELADO)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AtendimentoResponse> cancelar(
            @Parameter(description = "Identificador numérico do atendimento")
            @PathVariable Long id) {
        return ResponseEntity.ok(atendimentoService.cancelar(id));
    }

    @PatchMapping("/{id}/anotacoes-tecnicas")
    @Operation(
            summary = "Registrar, atualizar ou limpar anotações técnicas de um atendimento",
            description = "Registra, edita ou limpa (null, string vazia ou apenas espaços) o campo anotacoesTecnicas "
                    + "(texto livre longo) de um atendimento pertencente à cabeleireira autenticada em qualquer status, "
                    + "preservando integralmente status, dataHora, cliente, itens, precoPraticado e valorTotal.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Atendimento atualizado com as anotações técnicas persistidas"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido, corpo ausente ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Atendimento inexistente ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de mídia não suportado (utilize application/json)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<AtendimentoResponse> atualizarAnotacoesTecnicas(
            @Parameter(description = "Identificador numérico do atendimento")
            @PathVariable Long id,
            @Valid @RequestBody AtualizarAnotacoesTecnicasRequest request) {
        return ResponseEntity.ok(atendimentoService.atualizarAnotacoesTecnicas(id, request));
    }
}
