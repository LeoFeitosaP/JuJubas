package com.br.lfp.jujubas.financeiro.controller;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.financeiro.dto.DespesaRequest;
import com.br.lfp.jujubas.financeiro.dto.DespesaResponse;
import com.br.lfp.jujubas.financeiro.service.DespesaService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Endpoints REST do módulo financeiro para gestão de despesas com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/despesas")
@RequiredArgsConstructor
@Tag(name = "Financeiro — Despesas", description = "CRUD e filtragem de despesas do salão com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class DespesaController {

    private final DespesaService despesaService;

    @PostMapping
    @Operation(summary = "Cadastrar nova despesa operacional para a cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Despesa criada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, precisão monetária inválida ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DespesaResponse> criar(@Valid @RequestBody DespesaRequest request) {
        DespesaResponse criada = despesaService.criar(request);
        return ResponseEntity.created(URI.create("/despesas/" + criada.id())).body(criada);
    }

    @GetMapping
    @Operation(summary = "Listar despesas da cabeleireira autenticada com filtros opcionais")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de despesas ordenada por data decrescente"),
            @ApiResponse(responseCode = "400", description = "Filtro inválido (inicio posterior a fim ou data malformada)",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<DespesaResponse>> listar(
            @Parameter(description = "Data inicial inclusiva (formato ISO yyyy-MM-dd)")
            @RequestParam(name = "inicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @Parameter(description = "Data final inclusiva (formato ISO yyyy-MM-dd)")
            @RequestParam(name = "fim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @Parameter(description = "Filtro opcional por categoria (case-insensitive)")
            @RequestParam(name = "categoria", required = false) String categoria) {
        return ResponseEntity.ok(despesaService.listar(inicio, fim, categoria));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhar despesa por identificador")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dados completos da despesa"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Despesa inexistente ou pertencente a outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DespesaResponse> buscarPorId(
            @Parameter(description = "Identificador numérico da despesa")
            @PathVariable Long id) {
        return ResponseEntity.ok(despesaService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar despesa existente da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Despesa atualizada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, identificador inválido ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Despesa inexistente ou pertencente a outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<DespesaResponse> atualizar(
            @Parameter(description = "Identificador numérico da despesa")
            @PathVariable Long id,
            @Valid @RequestBody DespesaRequest request) {
        return ResponseEntity.ok(despesaService.atualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir definitivamente uma despesa da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Despesa excluída com sucesso"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Despesa inexistente ou pertencente a outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> excluir(
            @Parameter(description = "Identificador numérico da despesa")
            @PathVariable Long id) {
        despesaService.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
