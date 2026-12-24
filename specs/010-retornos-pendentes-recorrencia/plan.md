# Implementation Plan: Consulta de Retornos Pendentes (Alertas de Recorrência)

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/010-retornos-pendentes-recorrencia/spec.md`

## Summary

Implementar no backend do Software da Juju (card **[S4-01]**) o endpoint **`GET /retornos-pendentes`** de alertas passivos de recorrência para o Dashboard inicial, com isolamento estrito por cabeleireira autenticada e zero dependências circulares entre módulos. A solução (ver [research.md](./research.md)) cria `RetornoPendenteController`, `RetornoPendenteService` (com `Clock` injetável para testes determinísticos), `RetornoPendenteResponse` e a projeção `RetornoPendenteCandidato` no módulo `agenda`, além de uma única query JPQL anti-`N+1` em `AtendimentoRepository` com defesa em profundidade (`usuario.id = :usuarioId` em atendimento, cliente, serviço e subconsulta `NOT EXISTS` de agendamentos futuros a partir de `inicioDeHoje`), `c.ativo = true` e `s.diasRecorrencia > 0`. O serviço deduplica conclusões por `(clienteId, servicoId)`, filtra `dataPrevistaRetorno <= hoje`, consolida no máximo 1 alerta por cliente (serviço mais urgente) e ordena do retorno mais atrasado para o mais recente. Inclui testes espelhados em `agenda/{repository,service,controller}` e atualização da collection Postman (`08 - Retornos Pendentes (Alertas de Recorrência)`). Sem novas dependências, sem nova migration Flyway e sem alterações em `auth`, `cliente`, `catalogo` ou `financeiro`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`..`V3` inalteradas; `atendimento`, `item_atendimento`, `servico.dias_recorrencia`, `cliente.ativo` e índices de `usuario_id`), `ddl-auto=validate`, `open-in-view=false`  
**Testing**: JUnit 5 + Mockito (serviço com `Clock.fixed`), inspeção estrutural da `@Query` JPQL (`repository`) e `@WebMvcTest` com `SecurityConfig` e `JwtService` reais (`controller`); `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Consulta de retornos pendentes concluindo em `< 1 s` (SC-005), executada em uma única query SQL com projeção leve (sem `N+1` e sem carregar colunas `TEXT`)  
**Constraints**: Alterações de produção e testes restritas a `com.br.lfp.jujubas.agenda` (+ atualização da collection Postman em `backend/docs/postman/`); zero dependências circulares (`agenda -> {auth, cliente, catalogo}`); `200 OK` (incluindo `[]`); `401 Unauthorized` / `403 Forbidden` sem JWT válido; zero `500`; DTOs dedicados (sem expor entidades JPA ou `Usuario`); zero credenciais hardcoded no Postman  
**Scale/Scope**: 2 arquivos de produção atualizados (`AtendimentoRepository`, `AtendimentoExceptionHandler`) + 4 arquivos de produção novos (`RetornoPendenteCandidato`, `RetornoPendenteResponse`, `RetornoPendenteService`, `RetornoPendenteController`); 3 novas suítes de teste espelhadas em `agenda/{repository,service,controller}`; 1 collection Postman atualizada (`backend/docs/postman/software-da-juju.postman_collection.json`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Sem novas dependências, sem migration e retorno de `telefone` pronto para link `wa.me` no frontend (R3, R5). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL, Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Artefatos coesos exclusivamente em `agenda/` (`dto`, `repository`, `service`, `controller`, `exception`), DAG acíclico (`agenda -> {auth, cliente, catalogo}`) e testes espelhados em `src/test/java/com/br/lfp/jujubas/agenda/{repository,service,controller}` (R1, R2, R7). |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | `V1`..`V3` já contém todas as colunas exigidas; nenhuma alteração de schema e nenhuma credencial hardcoded na collection Postman (R5, R6). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` já protege `anyRequest().authenticated()` e libera `GET` no CORS; `AuthenticatedUserProvider` + filtro `usuario.id = :usuarioId` em todas as 4 entidades da query JPQL (R1, R4). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | `RetornoPendenteResponse` (record público) e `RetornoPendenteCandidato` (projeção interna), sem expor entidades JPA (R3, R4). |
| **5. Recorrência (`CONCLUIDO` + sem agendamento futuro)** | PASS | PASS | Considera exclusivamente `StatusAtendimento.CONCLUIDO`, `diasRecorrencia > 0`, `dataUltimoAtendimento + diasRecorrencia <= hoje` e `NOT EXISTS` agendamento `AGENDADO` com `dataHora >= inicioDeHoje` (R4). |
| **7. Validação e HTTP Semântico sem 500** | PASS | PASS | `200 OK` (incluindo `[]`), `401 Unauthorized` e `403 Forbidden` padronizados via `ApiErrorResponse`; `RetornoPendenteController` incluído em `AtendimentoExceptionHandler` (R1, R6). |

**Resultado**: todos os gates aprovados antes e depois da Phase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/010-retornos-pendentes-recorrencia/
├── spec.md                                # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                    # Checklist de qualidade da especificação (16/16)
├── plan.md                                # Este arquivo (/speckit.plan)
├── research.md                            # Phase 0: decisões técnicas R1–R7
├── data-model.md                          # Phase 1: entidades, projeção, DTO, query JPQL, algoritmo e DAG
├── quickstart.md                          # Phase 1: guia executável de validação
├── contracts/
│   └── retornos-pendentes-api.yaml        # Contrato OpenAPI 3.1 (GET /retornos-pendentes)
└── tasks.md                               # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
├── docs/
│   └── postman/
│       └── software-da-juju.postman_collection.json             # Atualizado: metadados + pasta 08 (Retornos Pendentes)
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                # Inalterado (JWT, SecurityConfig, AuthenticatedUserProvider, ApiErrorResponse)
    │   ├── cliente/                                             # Inalterado (zero imports de agenda)
    │   ├── catalogo/                                            # Inalterado (zero imports de agenda)
    │   ├── financeiro/                                          # Inalterado
    │   └── agenda/
    │       ├── dto/
    │       │   └── RetornoPendenteResponse.java                 # Novo: record plano com cliente, serviço, datas e diasEmAtraso
    │       ├── repository/
    │       │   ├── AtendimentoRepository.java                   # Atualizado: + findCandidatosRetornoPendente(...)
    │       │   └── RetornoPendenteCandidato.java                # Novo: record de projeção JPQL anti-N+1
    │       ├── service/
    │       │   └── RetornoPendenteService.java                  # Novo: elegibilidade, consolidação, ordenação e Clock
    │       ├── controller/
    │       │   └── RetornoPendenteController.java               # Novo: GET /retornos-pendentes
    │       └── exception/
    │           └── AtendimentoExceptionHandler.java             # Atualizado: assignableTypes += RetornoPendenteController.class
    └── test/java/com/br/lfp/jujubas/agenda/
        ├── (suítes existentes Semana 3)                         # Inalteradas e mantidas verdes
        ├── repository/
        │   └── RetornoPendenteQueryContractTest.java            # Novo: contrato estrutural da @Query JPQL
        ├── service/
        │   └── RetornoPendenteServiceTest.java                  # Novo: Clock.fixed, consolidação, fronteiras e ordenação
        └── controller/
            └── RetornoPendenteContractTest.java                 # Novo: GET /retornos-pendentes (200/[]/401/isolamento) com JWT real
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todos os artefatos de produção e testes desta feature concentram-se em `com.br.lfp.jujubas.agenda` (e seus subpacotes espelhados em `src/test/java/com/br/lfp/jujubas/agenda/`), garantindo zero dependências circulares, mais a atualização da collection Postman versionada em `backend/docs/postman/software-da-juju.postman_collection.json`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência, migration ou abstração extra.
