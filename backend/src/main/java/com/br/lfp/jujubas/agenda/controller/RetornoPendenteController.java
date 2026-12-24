package com.br.lfp.jujubas.agenda.controller;

import com.br.lfp.jujubas.agenda.dto.RetornoPendenteResponse;
import com.br.lfp.jujubas.agenda.service.RetornoPendenteService;
import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoint REST de alertas passivos de recorrência (Retornos Pendentes) para o Dashboard inicial,
 * com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/retornos-pendentes")
@RequiredArgsConstructor
@Tag(name = "Retornos Pendentes",
        description = "Alertas passivos de recorrência para o Dashboard inicial com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class RetornoPendenteController {

    private final RetornoPendenteService retornoPendenteService;

    @GetMapping
    @Operation(
            summary = "Listar clientes com retorno pendente da cabeleireira autenticada",
            description = "Retorna no máximo um alerta por cliente ativa cujo último atendimento CONCLUIDO "
                    + "de um serviço com diasRecorrencia > 0 atingiu ou ultrapassou o prazo de retorno "
                    + "(dataUltimoAtendimento + diasRecorrencia <= hoje) e que ainda não possua agendamento futuro "
                    + "(status AGENDADO com dataHora >= início de hoje). Ordenado do mais atrasado para o mais recente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200",
                    description = "Lista ordenada de retornos pendentes (ou lista vazia [] quando não houver pendências)"),
            @ApiResponse(responseCode = "401", description = "Token JWT ausente, inválido, adulterado ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado para o contexto autenticado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<RetornoPendenteResponse>> listar() {
        return ResponseEntity.ok(retornoPendenteService.listarRetornosPendentes());
    }
}
