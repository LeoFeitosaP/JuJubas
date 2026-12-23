package com.br.lfp.jujubas.catalogo.controller;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.catalogo.dto.ServicoRequest;
import com.br.lfp.jujubas.catalogo.dto.ServicoResponse;
import com.br.lfp.jujubas.catalogo.service.ServicoService;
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
import java.util.List;

/**
 * Endpoints REST do módulo de catálogo de serviços com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/servicos")
@RequiredArgsConstructor
@Tag(name = "Catálogo de Serviços", description = "CRUD e filtragem de serviços com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ServicoController {

    private final ServicoService servicoService;

    @PostMapping
    @Operation(summary = "Cadastrar novo serviço no catálogo da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Serviço cadastrado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou payload malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ServicoResponse> criar(@Valid @RequestBody ServicoRequest request) {
        ServicoResponse criado = servicoService.criar(request);
        return ResponseEntity.created(URI.create("/servicos/" + criado.id())).body(criado);
    }

    @GetMapping
    @Operation(summary = "Listar serviços ativos da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista ordenada de serviços ativos da cabeleireira autenticada"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<ServicoResponse>> listar(
            @Parameter(description = "Filtro opcional por categoria (case-insensitive)")
            @RequestParam(name = "categoria", required = false) String categoria,
            @Parameter(description = "Termo parcial opcional para busca em nomeVariacao (case-insensitive)")
            @RequestParam(name = "busca", required = false) String busca) {
        return ResponseEntity.ok(servicoService.listar(categoria, busca));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhar serviço ativo por identificador")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dados completos do serviço"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Serviço inexistente, inativo ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ServicoResponse> buscarPorId(
            @Parameter(description = "Identificador numérico do serviço")
            @PathVariable Long id) {
        return ResponseEntity.ok(servicoService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar serviço do catálogo")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Serviço atualizado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, identificador inválido ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Serviço inexistente, inativo ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ServicoResponse> atualizar(
            @Parameter(description = "Identificador numérico do serviço")
            @PathVariable Long id,
            @Valid @RequestBody ServicoRequest request) {
        return ResponseEntity.ok(servicoService.atualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Inativar serviço logicamente preservando atendimentos históricos")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Serviço inativado com sucesso"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Serviço inexistente, inativo ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> inativar(
            @Parameter(description = "Identificador numérico do serviço")
            @PathVariable Long id) {
        servicoService.inativar(id);
        return ResponseEntity.noContent().build();
    }
}
