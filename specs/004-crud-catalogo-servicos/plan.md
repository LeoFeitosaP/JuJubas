# Implementation Plan: Gestão Completa do Catálogo de Serviços com Isolamento de Domínio

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-15 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/004-crud-catalogo-servicos/spec.md`

## Summary

Implementar o CRUD completo do módulo `catalogo` (`POST /servicos`, `GET /servicos` com filtros opcionais `?categoria=` e `?busca=`, `GET /servicos/{id}`, `PUT /servicos/{id}`, `DELETE /servicos/{id}`) no Monólito Modular em `backend/` (card **[S2-03]**), garantindo isolamento estrito de domínio por cabeleireira autenticada e preservação integral do histórico de atendimentos e preços praticados. A solução adiciona a coluna `ativo BOOLEAN NOT NULL DEFAULT TRUE` e o índice `idx_servico_usuario_ativo` via migration Flyway `V3__adicionar_ativo_servico.sql`, evolui `Servico` para suportar inativação lógica (`soft delete`), estende `ServicoRepository` com consultas JPQL seguras para PostgreSQL filtradas por `usuarioId` e `ativo = true` e ordenadas por categoria e variação, introduz os DTOs `ServicoRequest` e `ServicoResponse` (`record`) com validação Bean Validation e precisão monetária `BigDecimal` (escala 2), encapsula a lógica de negócio em `ServicoService` reutilizando `AuthenticatedUserProvider` e `DomainOwnershipGuard` do módulo `auth` sem modificá-lo, expõe `ServicoController` protegido por JWT e `ServicoExceptionHandler` para conversão de erros de tipo de path em `400 Bad Request` padronizado (`ApiErrorResponse`), além de uma suíte dedicada de testes automatizados.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-flyway`, `flyway-database-postgresql`), Jackson 3 (fornecido pelo Spring Boot `4.2.0`), Lombok, PostgreSQL JDBC Driver, `springdoc-openapi-starter-webmvc-ui:3.2.1` (sem novas dependências em `backend/pom.xml`)  
**Storage**: PostgreSQL (Supabase/Neon), versionado via Flyway (`V1__criar_tabelas_iniciais.sql` e `V2__adicionar_ativo_cliente.sql` preservadas + nova `V3__adicionar_ativo_servico.sql` com `ativo BOOLEAN NOT NULL DEFAULT TRUE` e índice composto `idx_servico_usuario_ativo (usuario_id, ativo)`) e `spring.jpa.hibernate.ddl-auto=validate`  
**Testing**: JUnit 5 + Mockito + Spring Security Test + Spring WebMVC Test (`.\mvnw.cmd test` em `backend/`), cobrindo testes de entidade/migration, testes unitários de serviço e testes `@WebMvcTest` com JWT real e isolamento multi-cabeleireira  
**Target Platform**: JVM 21 (Docker Linux em produção no Render/Koyeb/Oracle Cloud; Windows PowerShell no desenvolvimento local)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Listagem agrupada e filtrada por categoria e/ou nome-variação respondendo abaixo de 1 segundo para catálogos típicos de salão (até 500 serviços ativos por cabeleireira), apoiadas pelo índice `idx_servico_usuario_ativo` e uso de `getReferenceById` na criação  
**Constraints**: Respeitar estritamente os cinco módulos (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`); manter todos os novos artefatos Java encapsulados em `com.br.lfp.jujubas.catalogo`; reutilizar `AuthenticatedUserProvider`, `DomainOwnershipGuard` e `ApiErrorResponse` do módulo `auth` sem duplicar validação JWT e sem alterar `auth/`; nunca expor a entidade `Servico` nos endpoints; retornar `401` sem token válido, `400` em validação/payload/path inválido e `404` anti-enumeração para registros inexistentes, inativos ou de outra profissional  
**Scale/Scope**: Migration `V3__adicionar_ativo_servico.sql`, evolução de `Servico` e `ServicoRepository`, novos pacotes `catalogo/dto`, `catalogo/exception`, `catalogo/service` e `catalogo/controller`, além de 3 classes de teste automatizado em `src/test/java/com/br/lfp/jujubas/catalogo/`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Operacional Zero & Pragmatismo de MVP** | PASS | PASS | Nenhuma nova dependência ou serviço pago; categorias em texto livre estruturado pela profissional; queries JPQL diretas sem Specification/QueryDSL desnecessários. |
| **2. Stack Obrigatória (Java 21, Spring Boot 3+, Spring Web/Data JPA/Security/Validation, PostgreSQL, Flyway)** | PASS | PASS | Utiliza integralmente a stack configurada em `backend/pom.xml` (`Spring Boot 4.2.0`, Java 21, Flyway, PostgreSQL, Bean Validation). |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Toda a implementação de negócio e web do catálogo reside exclusivamente em `com.br.lfp.jujubas.catalogo` (`entity`, `repository`, `dto`, `exception`, `service`, `controller`); `auth/` permanece inalterado e reutilizado. |
| **3. Flyway + `ddl-auto=validate` + Segredos externos** | PASS | PASS | Alteração de schema feita exclusivamente via `V3__adicionar_ativo_servico.sql`, mantendo `ddl-auto=validate` íntegro e zero segredos no código. |
| **4. Autenticação Stateless & Isolamento por Conta (`usuario_id`)** | PASS | PASS | Todas as rotas `/servicos/**` exigem JWT válido pela `SecurityFilterChain`; `ServicoService` resolve `usuarioId` via `AuthenticatedUserProvider`, filtra todas as queries por `usuarioId` + `ativo = true` e usa `DomainOwnershipGuard.requireOwned` (`404` anti-enumeração). |
| **5. Precisão Monetária (`BigDecimal` / `NUMERIC(10, 2)`), DTOs & Preservação de Histórico** | PASS | PASS | `precoPadrao` validado com `@PositiveOrZero` e `@Digits(integer = 8, fraction = 2)` em `BigDecimal` com escala 2; endpoints recebem `ServicoRequest` e retornam `ServicoResponse` (`record`) sem expor `Servico` ou `Usuario`; exclusão lógica (`ativo = false`) e reajustes de preço preservam integralmente `item_atendimento.preco_praticado`, cálculos 60/40 e retornos pendentes. |
| **7. Validação e Códigos HTTP Semânticos sem 500** | PASS | PASS | Bean Validation (`@NotBlank`, `@Size`, `@NotNull`, `@PositiveOrZero`, `@Digits`, `@Positive`) + `GlobalSecurityExceptionHandler` + `ServicoExceptionHandler` garantem `201`, `200`, `204`, `400`, `401` e `404` consistentes via `ApiErrorResponse`. |

## Project Structure

### Documentation (this feature)

```text
specs/004-crud-catalogo-servicos/
├── plan.md                                  # Este arquivo (/speckit.plan)
├── research.md                              # Saída da Phase 0 (decisões técnicas)
├── data-model.md                            # Saída da Phase 1 (migration V3, entidade, DTOs, repositório, service)
├── quickstart.md                            # Saída da Phase 1 (guia de validação executável)
├── contracts/
│   └── servicos-api.yaml                    # Contrato OpenAPI 3.1 (/servicos e /servicos/{id})
└── tasks.md                                 # Saída futura (/speckit.tasks - não criado pelo /speckit.plan)
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/
    │   ├── java/com/br/lfp/jujubas/
    │   │   ├── JujubasApplication.java                              # Existente (inalterado)
    │   │   ├── auth/                                                # Existente (inalterado; reutiliza AuthenticatedUserProvider, DomainOwnershipGuard, ApiErrorResponse)
    │   │   ├── cliente/                                             # Existente (inalterado)
    │   │   ├── catalogo/
    │   │   │   ├── entity/
    │   │   │   │   └── Servico.java                                 # Atualizada: campo ativo (Boolean), @PrePersist e inativar()
    │   │   │   ├── repository/
    │   │   │   │   └── ServicoRepository.java                       # Atualizada: mantém métodos [S2-01] + queries ativas/filtros por usuarioId
    │   │   │   ├── dto/
    │   │   │   │   ├── ServicoRequest.java                          # Novo: record de entrada com Bean Validation
    │   │   │   │   └── ServicoResponse.java                         # Novo: record de saída com factory from(Servico)
    │   │   │   ├── exception/
    │   │   │   │   └── ServicoExceptionHandler.java                 # Novo: @RestControllerAdvice escopado a ServicoController (400 em tipo de path inválido)
    │   │   │   ├── service/
    │   │   │   │   └── ServicoService.java                          # Novo: CRUD, normalização monetária/textual, filtros e isolamento via auth
    │   │   │   └── controller/
    │   │   │       └── ServicoController.java                       # Novo: POST/GET /servicos e GET/PUT/DELETE /servicos/{id}
    │   │   ├── agenda/                                              # Existente (inalterado)
    │   │   └── financeiro/                                          # Existente (inalterado)
    │   └── resources/
    │       ├── application.properties                               # Existente (inalterado)
    │       └── db/migration/
    │           ├── V1__criar_tabelas_iniciais.sql                   # Existente (inalterada)
    │           ├── V2__adicionar_ativo_cliente.sql                  # Existente (inalterada)
    │           └── V3__adicionar_ativo_servico.sql                  # Nova: coluna ativo BOOLEAN NOT NULL DEFAULT TRUE + idx_servico_usuario_ativo
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java                         # Existente (inalterado)
            ├── domain/DomainEntitiesMappingTest.java                # Existente (compatível via @Builder.Default em Servico.ativo)
            ├── auth/                                                # Existente (inalterado; TestJwtSupport reutilizável)
            ├── cliente/                                             # Existente (inalterado)
            └── catalogo/
                ├── ServicoEntityAndMigrationTest.java               # Novo: mapeamento ativo, @PrePersist, inativar(), validação e V3 SQL
                ├── ServicoServiceTest.java                          # Novo: testes unitários CRUD, filtros, escala monetária, soft delete e posse
                └── ServicoControllerSecurityAndIsolationTest.java   # Novo: @WebMvcTest com JWT real, 400/401/404 e isolamento A vs B
```

**Structure Decision**: A implementação preserva integralmente o único projeto Maven em `backend/` e os cinco pacotes de domínio existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), espelhando dentro de `catalogo/` exatamente a mesma organização de subpacotes adotada nos módulos `auth` e `cliente` (`entity`, `repository`, `dto`, `exception`, `service`, `controller`). O módulo `auth` permanece intacto e é consumido apenas por suas APIs públicas (`AuthenticatedUserProvider`, `DomainOwnershipGuard` e `ApiErrorResponse`). A alteração de banco é isolada na nova migration Flyway `V3__adicionar_ativo_servico.sql` sem tocar nas migrations anteriores (`V1` e `V2`).

## Complexity Tracking

Nenhuma violação constitucional identificada e nenhuma nova dependência externa adicionada ao `backend/pom.xml`.
