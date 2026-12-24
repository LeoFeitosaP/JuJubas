# Implementation Plan: CRUD Completo de Despesas do Salão com Isolamento de Domínio

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/012-crud-despesas-isolamento/spec.md`

## Summary

Implementar no backend do Software da Juju (card **[S4-03]**) o CRUD completo de **`Despesa`** no módulo **`financeiro`** (`POST /despesas`, `GET /despesas`, `GET /despesas/{id}`, `PUT /despesas/{id}`, `DELETE /despesas/{id}`), com precisão monetária em `BigDecimal` (`NUMERIC(10, 2)`), filtros opcionais por período inclusivo (`inicio`/`fim` em `LocalDate`) e `categoria` (case-insensitive), ordenação decrescente por `data` (`d.data DESC, d.id DESC`), exclusão física e **isolamento estrito de domínio** por cabeleireira autenticada via JWT. Conforme consolidado em [research.md](./research.md), a solução preserva integralmente `Despesa.java` (zero migrations Flyway e compatibilidade total com `DomainEntitiesMappingTest`), mantém os 4 métodos legados de `DespesaRepository`, adiciona 8 queries JPQL tipadas seguras para PostgreSQL, cria DTOs dedicados (`DespesaRequest`, `DespesaResponse`), tratamento específico de filtros/parâmetros (`DespesaExceptionHandler` + `InvalidDespesaFilterException`), 3 suítes de testes espelhadas em `financeiro/{repository,service,controller}` e a nova pasta `10 - Despesas (Financeiro)` na collection Postman versionada.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`–`V3` inalteradas; tabela `despesa` e índice `idx_despesa_usuario` já existem), `spring.jpa.hibernate.ddl-auto=validate`  
**Testing**: JUnit 5 + Mockito (unitário de serviço), inspeção estrutural via reflexão das `@Query` JPQL (repositório) e `@WebMvcTest` com `SecurityConfig`, `JwtService`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider` e `DomainOwnershipGuard` reais (controlador); execução via `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Listagens sem filtro, por período, por categoria e combinadas concluindo em `< 1 s` para até `2.000` despesas por profissional (`SC-004`), usando queries JPQL indexadas por `usuario_id`  
**Constraints**: Artefatos de produção e testes restritos ao módulo `com.br.lfp.jujubas.financeiro` (+ atualização de collection e environment Postman em `backend/docs/postman/`); `Despesa.java` e migrations inalterados; DAG acíclico (`financeiro -> auth`); `BigDecimal` exclusivo para valores monetários; zero exposição de entidade JPA; HTTP semântico (`201`, `200`, `204`, `400`, `401`, `403`, `404`) com zero `500`; zero credenciais hardcoded no Postman  
**Scale/Scope**: 1 arquivo de produção atualizado (`DespesaRepository`) + 6 arquivos de produção novos (`DespesaRequest`, `DespesaResponse`, `InvalidDespesaFilterException`, `DespesaExceptionHandler`, `DespesaService`, `DespesaController`); 3 novas suítes de testes espelhadas em `financeiro/{repository,service,controller}`; 2 arquivos Postman atualizados (`software-da-juju.postman_collection.json` e `software-da-juju-local.postman_environment.json`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Reutiliza infraestrutura existente, sem novas dependências Maven e sem migrations Flyway (R1, R2, R7). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL e Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todos os novos artefatos coesos exclusivamente em `financeiro/` (`dto`, `exception`, `repository`, `service`, `controller`), DAG acíclico `financeiro -> auth` e testes espelhados em `src/test/java/com/br/lfp/jujubas/financeiro/{repository,service,controller}` (R1, R7). |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | Tabela `despesa` e `idx_despesa_usuario` já existem desde `V1`; `Despesa.java` preservada; zero credenciais hardcoded no Postman (R2, R8). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` já protege `anyRequest().authenticated()` e libera `GET/POST/PUT/DELETE` no CORS; `AuthenticatedUserProvider`, `DomainOwnershipGuard` e filtro `d.usuario.id = :usuarioId` em todas as operações (R1, R4, R5). |
| **5. Precisão Monetária & Temporal (`BigDecimal` / `LocalDate`)** | PASS | PASS | `valor` exclusivamente em `BigDecimal` com `@DecimalMin("0.01")`, `@Digits(integer = 8, fraction = 2)` e `setScale(2, RoundingMode.UNNECESSARY)`; `data`, `inicio` e `fim` exclusivamente em `LocalDate` (R3, R4). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | `DespesaRequest` e `DespesaResponse` dedicados; entidade `Despesa` e `Usuario` nunca expostas diretamente (R2, [data-model.md](./data-model.md)). |
| **7. Validação e HTTP Semântico sem `500`** | PASS | PASS | `201`, `200`, `204`, `400` (`MethodArgumentNotValidException`, JSON malformado, `inicio > fim`, type mismatch), `401`/`403` e `404` anti-enumeração padronizados com `ApiErrorResponse` (R5, R6). |

**Resultado**: todos os gates aprovados antes e depois da Fase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/012-crud-despesas-isolamento/
├── spec.md                                # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                    # Checklist de qualidade da especificação (16/16)
├── plan.md                                # Este arquivo (/speckit.plan)
├── research.md                            # Phase 0: decisões técnicas R1–R8
├── data-model.md                          # Phase 1: entidade, DTOs, queries JPQL, matriz HTTP e DAG
├── quickstart.md                          # Phase 1: guia executável de validação
├── contracts/
│   └── despesas-api.yaml                  # Contrato OpenAPI 3.1 (/despesas e /despesas/{id})
└── tasks.md                               # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
├── docs/
│   └── postman/
│       ├── software-da-juju.postman_collection.json                   # Atualizado: metadados + vars + pasta 10 (Despesas)
│       └── software-da-juju-local.postman_environment.json            # Atualizado: + despesaId, despesaIdB
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                      # Inalterado
    │   ├── cliente/                                                   # Inalterado
    │   ├── catalogo/                                                  # Inalterado
    │   ├── agenda/                                                    # Inalterado
    │   └── financeiro/
    │       ├── entity/
    │       │   └── Despesa.java                                       # Inalterado (preserva DomainEntitiesMappingTest)
    │       ├── dto/
    │       │   ├── DespesaRequest.java                                # Novo: record com Bean Validation (descricao, valor, data, categoria)
    │       │   └── DespesaResponse.java                               # Novo: record de saída com factory from(Despesa)
    │       ├── exception/
    │       │   ├── InvalidDespesaFilterException.java                 # Novo: exceção 400 para inicio > fim
    │       │   └── DespesaExceptionHandler.java                       # Novo: @RestControllerAdvice escopado a DespesaController
    │       ├── repository/
    │       │   └── DespesaRepository.java                             # Atualizado: preserva 4 legados + 8 queries JPQL tipadas
    │       ├── service/
    │       │   └── DespesaService.java                                # Novo: CRUD, trim, escala BigDecimal, validação filtro e isolamento
    │       └── controller/
    │           └── DespesaController.java                             # Novo: POST/GET/PUT/DELETE /despesas com OpenAPI
    └── test/java/com/br/lfp/jujubas/
        └── financeiro/
            ├── repository/
            │   └── DespesaQueryContractTest.java                      # Novo: validação estrutural das 8 @Query JPQL
            ├── service/
            │   └── DespesaServiceTest.java                            # Novo: testes unitários JUnit 5 + Mockito
            └── controller/
                └── DespesaControllerSecurityAndIsolationTest.java     # Novo: @WebMvcTest (201/200/204/400/401/404 e isolamento A vs B)
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todos os artefatos de produção e testes ficam encapsulados em `com.br.lfp.jujubas.financeiro` (com testes espelhados em `src/test/java/com/br/lfp/jujubas/financeiro/{repository,service,controller}`), além da atualização dos arquivos Postman versionados em `backend/docs/postman/`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência, migration ou abstração extra foi adicionada.
