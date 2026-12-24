package com.br.lfp.jujubas.cliente.controller;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.cliente.dto.AniversarianteResponse;
import com.br.lfp.jujubas.cliente.service.AniversarianteService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoint REST de consulta de Aniversariantes do Dia e da Semana para o Dashboard e ação rápida
 * via WhatsApp, com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/clientes/aniversariantes")
@RequiredArgsConstructor
@Tag(name = "Clientes", description = "CRUD, busca e CRM de aniversariantes com isolamento estrito por cabeleireira")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class AniversarianteController {

    private final AniversarianteService aniversarianteService;

    @GetMapping
    @Operation(
            summary = "Listar aniversariantes do dia ou da semana da cabeleireira autenticada",
            description = "Retorna as clientes ativas cujo dia e mês de data_nascimento (ignorando o ano) "
                    + "coincidem com o período informado (DIA por padrão, ou SEMANA para janela móvel de 7 dias "
                    + "com tratamento correto de virada de mês e ano). Clientes sem data_nascimento são ignoradas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200",
                    description = "Lista ordenada cronologicamente de aniversariantes (ou lista vazia [])"),
            @ApiResponse(responseCode = "400", description = "Parâmetro periodo em branco ou com valor inválido",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token JWT ausente, inválido, adulterado ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado para o contexto autenticado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<List<AniversarianteResponse>> listar(
            @Parameter(description = "Escopo temporal da consulta: DIA (padrão quando omitido) ou SEMANA")
            @RequestParam(name = "periodo", required = false) String periodo) {
        return ResponseEntity.ok(aniversarianteService.listarAniversariantes(periodo));
    }
}
