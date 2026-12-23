package com.br.lfp.jujubas.cliente.controller;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.cliente.dto.ClienteRequest;
import com.br.lfp.jujubas.cliente.dto.ClienteResponse;
import com.br.lfp.jujubas.cliente.service.ClienteService;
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
 * Endpoints REST do módulo de clientes com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/clientes")
@RequiredArgsConstructor
@Tag(name = "Clientes", description = "CRUD e busca de clientes com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ClienteController {

    private final ClienteService clienteService;

    @PostMapping
    @Operation(summary = "Cadastrar nova cliente no domínio da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cliente cadastrada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos ou payload malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ClienteResponse> criar(@Valid @RequestBody ClienteRequest request) {
        ClienteResponse criada = clienteService.criar(request);
        return ResponseEntity.created(URI.create("/clientes/" + criada.id())).body(criada);
    }

    @GetMapping
    @Operation(summary = "Listar clientes ativas da cabeleireira autenticada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de clientes ativas da cabeleireira autenticada"),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<ClienteResponse>> listar(
            @Parameter(description = "Termo parcial case-insensitive para filtro por nome ou telefone")
            @RequestParam(name = "busca", required = false) String busca) {
        return ResponseEntity.ok(clienteService.listar(busca));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhar cliente ativa por identificador")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dados completos da cliente"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Cliente inexistente, inativa ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ClienteResponse> buscarPorId(
            @Parameter(description = "Identificador numérico da cliente")
            @PathVariable Long id) {
        return ResponseEntity.ok(clienteService.buscarPorId(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualizar dados cadastrais da cliente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cliente atualizada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Dados inválidos, identificador inválido ou JSON malformado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Cliente inexistente, inativa ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ClienteResponse> atualizar(
            @Parameter(description = "Identificador numérico da cliente")
            @PathVariable Long id,
            @Valid @RequestBody ClienteRequest request) {
        return ResponseEntity.ok(clienteService.atualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Inativar cliente logicamente preservando histórico")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Cliente inativada com sucesso"),
            @ApiResponse(responseCode = "400", description = "Identificador inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Cliente inexistente, inativa ou de outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<Void> inativar(
            @Parameter(description = "Identificador numérico da cliente")
            @PathVariable Long id) {
        clienteService.inativar(id);
        return ResponseEntity.noContent().build();
    }
}
