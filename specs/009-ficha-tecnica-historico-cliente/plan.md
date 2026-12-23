# Implementation Plan: Ficha Técnica e Histórico Cronológico por Cliente

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-23` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/009-ficha-tecnica-historico-cliente/spec.md`

## Summary

Implementar no backend do Software da Juju (card **[S3-04]**) o salvamento/edição de `anotacoesTecnicas` (fórmulas, misturas, tintas e observações livres de texto longo) em atendimentos e a consulta do histórico cronológico completo (ficha técnica) por cliente, com isolamento estrito por cabeleireira autenticada e zero dependências circulares. A abordagem (ver [research.md](./research.md)) expõe `PATCH /atendimentos/{id}/anotacoes-tecnicas` (no `AtendimentoController`, retornando `AtendimentoResponse`) e `GET /clientes/{clienteId}/historico` (no novo `ClienteHistoricoController` dentro de `agenda.controller`, com filtros opcionais `status` e `apenasComAnotacoes`, retornando `List<HistoricoAtendimentoClienteResponse>` ordenado `dataHora DESC, id DESC`), refina `Atendimento.concluir(String)` para preservar anotações pré-existentes quando omitidas, adiciona 4 queries JPQL consolidadas anti-`N+1` (`DISTINCT` + `LEFT JOIN FETCH`) com defesa em profundidade (`clienteId` + `usuarioId`), e valida posse da cliente antes da leitura (permitindo histórico de clientes inativadas logicamente). Sem novas dependências, sem nova migration Flyway e sem alterações em `auth`, `cliente`, `catalogo` ou `financeiro`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`..`V3` inalteradas; colunas `atendimento.anotacoes_tecnicas TEXT`, `atendimento.status VARCHAR(50)` com `CHECK`, `atendimento.data_hora`, `atendimento.usuario_id`, `atendimento.cliente_id` e `idx_atendimento_usuario`), `ddl-auto=validate`, `open-in-view=false`  
**Testing**: JUnit 5 + Mockito (domínio e serviço), inspeção de contrato das queries JPQL (`repository`) e `@WebMvcTest` com JWT real (`controller`) para contratos HTTP, segurança e erros; `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Edição de anotações e consulta do histórico completo respondendo em < 1 s (SC-001, SC-005), com carregamento consolidado em única consulta SQL (`DISTINCT` + `LEFT JOIN FETCH`) sem `N+1`  
**Constraints**: Alterações restritas a `com.br.lfp.jujubas.agenda` (produção e testes espelhados); zero dependências circulares (`agenda -> {cliente, catalogo, auth}`, zero `cliente -> agenda`); `404 Not Found` anti-enumeração verificado antes de mutação/leitura; `400 Bad Request` para IDs/filtros inválidos ou JSON malformado; `401 Unauthorized` sem JWT válido; zero `500`; DTOs dedicados (sem expor entidades JPA); preservação total de `status`, `dataHora`, `cliente`, `itens`, `precoPraticado` e `valorTotal`  
**Scale/Scope**: 5 arquivos de produção atualizados (`Atendimento`, `AtendimentoRepository`, `AtendimentoService`, `AtendimentoController`, `AtendimentoExceptionHandler`) + 3 arquivos de produção novos (`AtualizarAnotacoesTecnicasRequest`, `HistoricoAtendimentoClienteResponse`, `ClienteHistoricoController`); 4 novas suítes de teste espelhadas em `agenda/{entity,service,repository,controller}`; suítes `[S3-01]`, `[S3-02]`, `[S3-03]` e `cliente/` mantidas verdes

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Sem novas dependências, sem migration, sem abstrações artificiais entre `cliente` e `agenda` (R2, R7). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL, Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todas as alterações em `agenda/` (`entity`, `dto`, `repository`, `service`, `controller`, `exception`) com grafo acíclico (`agenda -> cliente`, nunca `cliente -> agenda`) e testes espelhados em `src/test/java/com/br/lfp/jujubas/agenda/{entity,service,repository,controller}` (R2, R8). |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | `V1` já contém `anotacoes_tecnicas TEXT`; nenhuma alteração de schema (R7). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` já permite `GET`/`PATCH` no CORS e protege `anyRequest().authenticated()`; `DomainOwnershipGuard` + filtro explícito `usuarioId` em defesa em profundidade (R6). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | Novos `AtualizarAnotacoesTecnicasRequest` e `HistoricoAtendimentoClienteResponse` + reuso de `AtendimentoResponse`/`ItemAtendimentoResponse` (R4). |
| **5. Preservação de Histórico (`ItemAtendimento` / `valorTotal`)** | PASS | PASS | Edição de anotações nunca recalcula `valorTotal` nem altera `itens`/`precoPraticado`; histórico consultável mesmo após inativação/reajuste de cliente ou serviço (R3, R6). |
| **5. Ficha Técnica (`anotacoes_tecnicas`)** | PASS | PASS | Texto livre longo (`TEXT`) editável no atendimento e preservado quando omitido na conclusão `[S3-03]`, compondo o histórico cronológico decrescente da cliente (R1, R3, R5). |
| **7. Validação e HTTP Semântico sem 500** | PASS | PASS | `200` OK (incluindo `[]`), `400` Bad Request, `401` Unauthorized, `404` Not Found (anti-enumeração), `415` Unsupported Media Type via `ApiErrorResponse` (R6). |

**Resultado**: todos os gates aprovados antes e depois da Phase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/009-ficha-tecnica-historico-cliente/
├── spec.md                              # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                  # Checklist de qualidade da especificação (16/16)
├── plan.md                              # Este arquivo (/speckit.plan)
├── research.md                          # Phase 0: decisões técnicas R1–R8
├── data-model.md                        # Phase 1: domínio, DTOs, queries anti-N+1, fluxos e DAG
├── quickstart.md                        # Phase 1: guia executável de validação
├── contracts/
│   └── ficha-tecnica-api.yaml           # Contrato OpenAPI 3.1 (PATCH anotações, compat. /concluir, GET histórico)
└── tasks.md                             # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                     # Inalterado (JWT, SecurityConfig com GET/PATCH, DomainOwnershipGuard, GlobalSecurityExceptionHandler)
    │   ├── cliente/                                                  # Inalterado (ClienteRepository.findByIdAndUsuarioId já existente; zero imports de agenda)
    │   ├── catalogo/                                                 # Inalterado
    │   ├── financeiro/                                               # Inalterado
    │   └── agenda/
    │       ├── entity/
    │       │   └── Atendimento.java                                  # Atualizada: + atualizarAnotacoesTecnicas(String), normalizarAnotacoesTecnicas(String); refina concluir(String)
    │       ├── dto/
    │       │   ├── AtualizarAnotacoesTecnicasRequest.java            # Novo: record(String anotacoesTecnicas)
    │       │   ├── HistoricoAtendimentoClienteResponse.java          # Novo: record de histórico com itens ordenados (reutiliza ItemAtendimentoResponse)
    │       │   └── (demais DTOs)                                     # Inalterados (AtendimentoResponse e ItemAtendimentoResponse reutilizados)
    │       ├── repository/
    │       │   └── AtendimentoRepository.java                        # Atualizado: + 4 queries JPQL consolidadas DISTINCT + LEFT JOIN FETCH (DESC)
    │       ├── service/
    │       │   └── AtendimentoService.java                           # Atualizado: + atualizarAnotacoesTecnicas(Long, AtualizarAnotacoesTecnicasRequest), listarHistoricoPorCliente(Long, StatusAtendimento, Boolean)
    │       ├── controller/
    │       │   ├── AtendimentoController.java                        # Atualizado: + PATCH /{id}/anotacoes-tecnicas + nota de compatibilidade em /{id}/concluir
    │       │   └── ClienteHistoricoController.java                   # Novo: GET /clientes/{clienteId}/historico (zero ciclo com cliente)
    │       └── exception/
    │           └── AtendimentoExceptionHandler.java                  # Atualizado: assignableTypes = {AtendimentoController, ClienteHistoricoController}
    └── test/java/com/br/lfp/jujubas/agenda/
        ├── (testes existentes [S3-01], [S3-02], [S3-03])             # Inalterados e mantidos verdes
        ├── entity/
        │   └── AtendimentoFichaTecnicaDomainTest.java                # Novo: edição, texto longo, limpeza, preservação e concluir(null)
        ├── service/
        │   └── AtendimentoFichaTecnicaServiceTest.java               # Novo: @Transactional, seleção das 4 queries, cliente inativada, isolamento
        ├── repository/
        │   └── AtendimentoHistoricoQueryContractTest.java            # Novo: contrato das @Query anti-N+1, filtros e ORDER BY DESC
        └── controller/
            └── AtendimentoFichaTecnicaContractTest.java              # Novo: PATCH anotações e GET histórico (200/400/401/404/415) com JWT real
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todas as criações e edições concentram-se exclusivamente em `com.br.lfp.jujubas.agenda` (incluindo `ClienteHistoricoController` para evitar dependência circular `cliente <-> agenda`) e em seus subpacotes espelhados de testes em `src/test/java/com/br/lfp/jujubas/agenda/`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência, migration ou abstração extra.
