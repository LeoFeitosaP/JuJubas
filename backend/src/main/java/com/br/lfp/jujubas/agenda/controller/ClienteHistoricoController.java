package com.br.lfp.jujubas.agenda.controller;

import com.br.lfp.jujubas.agenda.dto.HistoricoAtendimentoClienteResponse;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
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
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoint REST de consulta do histórico cronológico completo (ficha técnica) por cliente.
 * Mantido no módulo {@code agenda} para preservar o grafo acíclico de dependências
 * (zero imports de {@code cliente} para {@code agenda}).
 */
@RestController
@RequestMapping("/clientes")
@RequiredArgsConstructor
@Tag(name = "Clientes", description = "CRUD e busca de clientes com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ClienteHistoricoController {

    private final AtendimentoService atendimentoService;

    @GetMapping("/{clienteId}/historico")
    @Operation(
            summary = "Consultar histórico cronológico completo (ficha técnica) da cliente",
            description = "Retorna todos os atendimentos da cliente informada pertencente à cabeleireira autenticada, "
                    + "ordenados por dataHora decrescente (do mais recente para o mais antigo) com desempate por id decrescente. "
                    + "Clientes próprias inativadas logicamente permanecem consultáveis.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Histórico cronológico decrescente da cliente (ou lista vazia)"),
            @ApiResponse(responseCode = "400", description = "Parâmetro clienteId, status ou apenasComAnotacoes inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Cliente inexistente ou pertencente a outra cabeleireira",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<HistoricoAtendimentoClienteResponse>> listarHistoricoPorCliente(
            @Parameter(description = "Identificador numérico da cliente")
            @PathVariable Long clienteId,
            @Parameter(description = "Filtro opcional pela situação do atendimento")
            @RequestParam(name = "status", required = false) StatusAtendimento status,
            @Parameter(description = "Quando true, retorna apenas atendimentos com anotacoesTecnicas preenchida")
            @RequestParam(name = "apenasComAnotacoes", required = false) Boolean apenasComAnotacoes) {
        return ResponseEntity.ok(atendimentoService.listarHistoricoPorCliente(
                clienteId, status, apenasComAnotacoes));
    }
}
