# Implementation Plan: Transições de Status do Atendimento

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-23` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/008-transicoes-status-atendimento/spec.md`

## Summary

Implementar no módulo `agenda` (card **[S3-03]**) o ciclo de vida estrito de transições de status do `Atendimento` (`AGENDADO -> CONCLUIDO` e `AGENDADO -> CANCELADO`) com isolamento absoluto por cabeleireira autenticada. A abordagem (ver [research.md](./research.md)) expõe dois endpoints REST explícitos — `PATCH /atendimentos/{id}/concluir` (com corpo opcional `ConcluirAtendimentoRequest` aceitando `anotacoesTecnicas`, compatível com `[S3-04]`) e `PATCH /atendimentos/{id}/cancelar` —, encapsula a máquina de estados no próprio domínio (`StatusAtendimento.podeTransitarPara`, `Atendimento.concluir`, `Atendimento.cancelar`), mapeia a nova exceção `InvalidAtendimentoStatusTransitionException` para HTTP `409 Conflict` no `AtendimentoExceptionHandler` existente, garante precedência da verificação de posse (`404 Not Found` anti-enumeração via `findWithDetalhesByIdAndUsuarioId` + `DomainOwnershipGuard`) sobre a máquina de estados e preserva integralmente `itens`, `precoPraticado` e `valorTotal`. Sem novas dependências, sem nova migration Flyway e sem alterações em `auth`, `cliente`, `catalogo` ou `financeiro`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`..`V3` inalteradas; colunas `atendimento.status` já com `CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO'))` e `atendimento.anotacoes_tecnicas TEXT`), `ddl-auto=validate`, `open-in-view=false`  
**Testing**: JUnit 5 + Mockito (domínio e serviço) + `@WebMvcTest` com JWT real (`TestJwtSupport`) para contratos, segurança e erros; `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Conclusão e cancelamento atômicos respondendo em < 1 s (SC-001), com única leitura via `JOIN FETCH` e única escrita transacional  
**Constraints**: Alterações restritas a `com.br.lfp.jujubas.agenda` (produção e testes espelhados); `409 Conflict` para transições inválidas, `404 Not Found` anti-enumeração verificado antes da máquina de estados, `400 Bad Request` para ID inválido/JSON malformado, `401 Unauthorized` sem JWT válido; zero `500`; preservação total de `itens`, `precoPraticado` e `valorTotal`; DTOs dedicados (sem expor entidades JPA)  
**Scale/Scope**: 5 arquivos de produção atualizados (`StatusAtendimento`, `Atendimento`, `AtendimentoService`, `AtendimentoController`, `AtendimentoExceptionHandler`) + 2 arquivos de produção novos (`ConcluirAtendimentoRequest`, `InvalidAtendimentoStatusTransitionException`); 3 novas suítes de teste espelhadas em `agenda/{entity,service,controller}`; suítes `[S3-01]` e `[S3-02]` existentes mantidas verdes

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Sem novas dependências, sem migration, sem biblioteca externa de state machine (R2, R7, R8). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL, Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todas as alterações em `agenda/` (`entity`, `dto`, `exception`, `service`, `controller`) e testes espelhados em `src/test/java/com/br/lfp/jujubas/agenda/{entity,service,controller}`. |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | `V1` já contém `status` (`CHECK`) e `anotacoes_tecnicas TEXT`; nenhuma alteração de schema (R7). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` já protege `anyRequest().authenticated()` e permite `PATCH` no CORS; `findWithDetalhesByIdAndUsuarioId` + `DomainOwnershipGuard` executados **antes** da máquina de estados (R4). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | Novo `ConcluirAtendimentoRequest` (record) para entrada opcional e `AtendimentoResponse` reutilizado na saída. |
| **5. Preservação de Histórico (`ItemAtendimento` / `valorTotal`)** | PASS | PASS | Transições nunca recalculam `valorTotal` nem alteram `itens`/`precoPraticado`, mesmo com cliente/serviço inativos ou reajustados (R6). |
| **5. Ciclo de Vida do Atendimento** | PASS | PASS | Reutiliza `StatusAtendimento` (`AGENDADO`, `CONCLUIDO`, `CANCELADO`); impõe transições estritas no domínio preparando base confiável para Financeiro (60%/40%) e recorrência da Semana 4 (R2). |
| **7. Validação e HTTP Semântico sem 500** | PASS | PASS | `200` OK, `400` Bad Request, `401` Unauthorized, `404` Not Found (anti-enumeração), `409` Conflict (transição inválida) via `ApiErrorResponse` (R3). |

**Resultado**: todos os gates aprovados antes e depois da Phase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/008-transicoes-status-atendimento/
├── spec.md                              # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                  # Checklist de qualidade da especificação
├── plan.md                              # Este arquivo (/speckit.plan)
├── research.md                          # Phase 0: decisões técnicas R1–R8
├── data-model.md                        # Phase 1: matriz de estados, métodos de domínio, DTO, exceção e fluxo
├── quickstart.md                        # Phase 1: guia executável de validação
├── contracts/
│   └── atendimentos-api.yaml            # Contrato OpenAPI 3.1 (v1.2.0: /concluir e /cancelar)
└── tasks.md                             # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                # Inalterado (SecurityConfig já permite PATCH; JWT + DomainOwnershipGuard + GlobalSecurityExceptionHandler)
    │   ├── cliente/                                             # Inalterado
    │   ├── catalogo/                                            # Inalterado
    │   ├── financeiro/                                          # Inalterado
    │   └── agenda/
    │       ├── entity/
    │       │   ├── StatusAtendimento.java                       # Atualizada: + podeTransitarPara(StatusAtendimento)
    │       │   ├── Atendimento.java                             # Atualizada: + concluir(String), cancelar()
    │       │   └── ItemAtendimento.java                         # Inalterada
    │       ├── dto/
    │       │   ├── ConcluirAtendimentoRequest.java              # Novo: record(String anotacoesTecnicas) opcional
    │       │   └── (demais DTOs)                                # Inalterados (AtendimentoResponse reutilizado)
    │       ├── exception/
    │       │   ├── InvalidAtendimentoStatusTransitionException.java  # Novo: exceção de domínio (409 Conflict)
    │       │   ├── InvalidAgendaFilterException.java            # Inalterada
    │       │   └── AtendimentoExceptionHandler.java             # Atualizado: + handler 409 Conflict
    │       ├── repository/
    │       │   └── AtendimentoRepository.java                   # Inalterado (reutiliza findWithDetalhesByIdAndUsuarioId)
    │       ├── service/
    │       │   └── AtendimentoService.java                      # Atualizado: + concluir(Long, ConcluirAtendimentoRequest), cancelar(Long)
    │       └── controller/
    │           └── AtendimentoController.java                   # Atualizado: + PATCH /{id}/concluir e PATCH /{id}/cancelar + OpenAPI
    └── test/java/com/br/lfp/jujubas/agenda/
        ├── AtendimentoServiceTest.java                          # Existente [S3-01] (inalterado)
        ├── AtendimentoControllerSecurityAndIsolationTest.java   # Existente [S3-01] (inalterado)
        ├── AtendimentoContractAndErrorHandlingTest.java         # Existente [S3-01] (inalterado)
        ├── entity/
        │   ├── AtendimentoValorTotalDomainTest.java             # Existente [S3-02] (inalterado)
        │   └── AtendimentoStatusTransitionDomainTest.java       # Novo: matriz 3×3, concluir/cancelar, normalização, preservação
        ├── service/
        │   ├── AtendimentoPrecoPraticadoServiceTest.java        # Existente [S3-02] (inalterado)
        │   └── AtendimentoStatusTransitionServiceTest.java      # Novo: @Transactional, posse antes do status, inativos, bloqueios
        └── controller/
            ├── AtendimentoItensPrecoPraticadoContractTest.java  # Existente [S3-02] (inalterado)
            └── AtendimentoStatusTransitionContractTest.java     # Novo: PATCH /concluir e /cancelar, 200/400/401/404/409
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todas as criações e edições concentram-se exclusivamente em `com.br.lfp.jujubas.agenda` e em seus subpacotes espelhados de testes em `src/test/java/com/br/lfp/jujubas/agenda/`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência ou migration nova.
