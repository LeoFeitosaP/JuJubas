package com.br.lfp.jujubas.financeiro.controller;

import com.br.lfp.jujubas.auth.dto.ApiErrorResponse;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.financeiro.dto.ResumoFinanceiroResponse;
import com.br.lfp.jujubas.financeiro.service.ResumoFinanceiroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Endpoint REST do módulo financeiro para consulta consolidada do resumo financeiro (60/40)
 * com isolamento estrito por cabeleireira autenticada.
 */
@RestController
@RequestMapping("/financeiro")
@RequiredArgsConstructor
@Tag(name = "Financeiro — Resumo",
        description = "Fechamento financeiro consolidado por período (60% salão / 40% profissional)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class ResumoFinanceiroController {

    private final ResumoFinanceiroService resumoFinanceiroService;

    @GetMapping("/resumo")
    @Operation(
            summary = "Consultar resumo financeiro consolidado da cabeleireira autenticada",
            description = "Consolida atendimentos CONCLUIDO (faturamento bruto), divisão 60% salão / 40% profissional, "
                    + "total de despesas e saldo líquido (valorSalao - totalDespesas) no período informado. "
                    + "Quando dataInicio e dataFim são omitidos, utiliza automaticamente o mês civil corrente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo financeiro consolidado com sucesso"),
            @ApiResponse(responseCode = "400",
                    description = "Intervalo inválido (dataInicio > dataFim), período incompleto ou data malformada",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Acesso negado pelo filtro de segurança",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
    })
    public ResponseEntity<ResumoFinanceiroResponse> consultarResumo(
            @Parameter(description = "Data inicial inclusiva do período (formato ISO yyyy-MM-dd)")
            @RequestParam(name = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @Parameter(description = "Data final inclusiva do período (formato ISO yyyy-MM-dd)")
            @RequestParam(name = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return ResponseEntity.ok(resumoFinanceiroService.consultarResumo(dataInicio, dataFim));
    }
}
