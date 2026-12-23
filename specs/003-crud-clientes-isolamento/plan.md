# Implementation Plan: Gestão Completa de Clientes com Isolamento de Domínio

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-14 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/003-crud-clientes-isolamento/spec.md`

## Summary

Implementar o CRUD completo do módulo `cliente` (`POST /clientes`, `GET /clientes` com busca opcional `?busca=`, `GET /clientes/{id}`, `PUT /clientes/{id}`, `DELETE /clientes/{id}`) no Monólito Modular em `backend/` (card **[S2-02]**), garantindo isolamento estrito de domínio por cabeleireira autenticada e preservação do histórico de atendimentos. A solução adiciona a coluna `ativo BOOLEAN NOT NULL DEFAULT TRUE` e o índice `idx_cliente_usuario_ativo` via migration Flyway `V2__adicionar_ativo_cliente.sql`, evolui `Cliente` para suportar inativação lógica (`soft delete`), estende `ClienteRepository` com consultas JPQL seguras para PostgreSQL filtradas por `usuarioId` e `ativo = true`, introduz os DTOs `ClienteRequest` e `ClienteResponse` (`record`), encapsula a lógica de negócio em `ClienteService` reutilizando `AuthenticatedUserProvider` e `DomainOwnershipGuard` do módulo `auth` sem modificá-lo, expõe `ClienteController` protegido por JWT e `ClienteExceptionHandler` para conversão de erros de tipo de path em `400 Bad Request` padronizado (`ApiErrorResponse`), além de uma suíte dedicada de testes automatizados.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-flyway`, `flyway-database-postgresql`), Jackson 3 (fornecido pelo Spring Boot `4.2.0`), Lombok, PostgreSQL JDBC Driver, `springdoc-openapi-starter-webmvc-ui:3.2.1` (sem novas dependências em `backend/pom.xml`)  
**Storage**: PostgreSQL (Supabase/Neon), versionado via Flyway (`V1__criar_tabelas_iniciais.sql` preservada + nova `V2__adicionar_ativo_cliente.sql` com `ativo BOOLEAN NOT NULL DEFAULT TRUE` e índice composto `idx_cliente_usuario_ativo (usuario_id, ativo)`) e `spring.jpa.hibernate.ddl-auto=validate`  
**Testing**: JUnit 5 + Mockito + Spring Security Test + Spring WebMVC Test (`.\mvnw.cmd test` em `backend/`), cobrindo testes de entidade/migration, testes unitários de serviço e testes `@WebMvcTest` com JWT real e isolamento multi-cabeleireira  
**Target Platform**: JVM 21 (Docker Linux em produção no Render/Koyeb/Oracle Cloud; Windows PowerShell no desenvolvimento local)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Listagem e busca case-insensitive por nome/telefone respondendo abaixo de 1 segundo para carteiras típicas de salão (até 1.000 clientes ativas por cabeleireira), apoiadas pelo índice `idx_cliente_usuario_ativo` e uso de `getReferenceById` na criação  
**Constraints**: Respeitar estritamente os cinco módulos (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`); manter todos os novos artefatos Java encapsulados em `com.br.lfp.jujubas.cliente`; reutilizar `AuthenticatedUserProvider`, `DomainOwnershipGuard` e `ApiErrorResponse` do módulo `auth` sem duplicar validação JWT e sem alterar `auth/`; nunca expor a entidade `Cliente` nos endpoints; retornar `401` sem token válido, `400` em validação/payload/path inválido e `404` anti-enumeração para registros inexistentes, inativos ou de outra profissional  
**Scale/Scope**: Migration `V2__adicionar_ativo_cliente.sql`, evolução de `Cliente` e `ClienteRepository`, novos pacotes `cliente/dto`, `cliente/exception`, `cliente/service` e `cliente/controller`, além de 3 classes de teste automatizado em `src/test/java/com/br/lfp/jujubas/cliente/`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Operacional Zero & Pragmatismo de MVP** | PASS | PASS | Nenhuma nova dependência ou serviço pago; telefone preservado pronto para sanitização futura em links `wa.me`; queries JPQL simples e diretas sem abstrações pesadas. |
| **2. Stack Obrigatória (Java 21, Spring Boot 3+, Spring Web/Data JPA/Security/Validation, PostgreSQL, Flyway)** | PASS | PASS | Utiliza integralmente a stack configurada em `backend/pom.xml` (`Spring Boot 4.2.0`, Java 21, Flyway, PostgreSQL, Bean Validation). |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Toda a implementação de negócio e web de clientes reside exclusivamente em `com.br.lfp.jujubas.cliente` (`entity`, `repository`, `dto`, `exception`, `service`, `controller`); `auth/` permanece inalterado e reutilizado. |
| **3. Flyway + `ddl-auto=validate` + Segredos externos** | PASS | PASS | Alteração de schema feita exclusivamente via `V2__adicionar_ativo_cliente.sql`, mantendo `ddl-auto=validate` íntegro e zero segredos no código. |
| **4. Autenticação Stateless & Isolamento por Conta (`usuario_id`)** | PASS | PASS | Todas as rotas `/clientes/**` exigem JWT válido pela `SecurityFilterChain`; `ClienteService` resolve `usuarioId` via `AuthenticatedUserProvider`, filtra todas as queries por `usuarioId` + `ativo = true` e usa `DomainOwnershipGuard.requireOwned` (`404` anti-enumeração). |
| **5. Contrato de API (DTOs) & Preservação de Histórico** | PASS | PASS | Endpoints recebem `ClienteRequest` e retornam `ClienteResponse` (`record`), sem expor `Cliente` ou `Usuario`; exclusão lógica (`ativo = false`) preserva integralmente `atendimento`, `item_atendimento` e cálculos 60/40. |
| **7. Validação e Códigos HTTP Semânticos sem 500** | PASS | PASS | Bean Validation (`@NotBlank`, `@Size`, `@PastOrPresent`) + `GlobalSecurityExceptionHandler` + `ClienteExceptionHandler` garantem `201`, `200`, `204`, `400`, `401` e `404` consistentes via `ApiErrorResponse`. |

## Project Structure

### Documentation (this feature)

```text
specs/003-crud-clientes-isolamento/
├── plan.md                                  # Este arquivo (/speckit.plan)
├── research.md                              # Saída da Phase 0 (decisões técnicas)
├── data-model.md                            # Saída da Phase 1 (migration V2, entidade, DTOs, repositório, service)
├── quickstart.md                            # Saída da Phase 1 (guia de validação executável)
├── contracts/
│   └── clientes-api.yaml                    # Contrato OpenAPI 3.1 (/clientes e /clientes/{id})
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
    │   │   ├── cliente/
    │   │   │   ├── entity/
    │   │   │   │   └── Cliente.java                                 # Atualizada: campo ativo (Boolean), @PrePersist e inativar()
    │   │   │   ├── repository/
    │   │   │   │   └── ClienteRepository.java                       # Atualizada: mantém métodos [S2-01] + queries ativas/busca por usuarioId
    │   │   │   ├── dto/
    │   │   │   │   ├── ClienteRequest.java                          # Novo: record de entrada com Bean Validation
    │   │   │   │   └── ClienteResponse.java                         # Novo: record de saída com factory from(Cliente)
    │   │   │   ├── exception/
    │   │   │   │   └── ClienteExceptionHandler.java                 # Novo: @RestControllerAdvice escopado a ClienteController (400 em tipo de path inválido)
    │   │   │   ├── service/
    │   │   │   │   └── ClienteService.java                          # Novo: CRUD, normalização, busca e isolamento via auth
    │   │   │   └── controller/
    │   │   │       └── ClienteController.java                       # Novo: POST/GET /clientes e GET/PUT/DELETE /clientes/{id}
    │   │   ├── catalogo/                                            # Existente (inalterado)
    │   │   ├── agenda/                                              # Existente (inalterado)
    │   │   └── financeiro/                                          # Existente (inalterado)
    │   └── resources/
    │       ├── application.properties                               # Existente (inalterado)
    │       └── db/migration/
    │           ├── V1__criar_tabelas_iniciais.sql                   # Existente (inalterada)
    │           └── V2__adicionar_ativo_cliente.sql                  # Nova: coluna ativo BOOLEAN NOT NULL DEFAULT TRUE + idx_cliente_usuario_ativo
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java                         # Existente (inalterado)
            ├── domain/DomainEntitiesMappingTest.java                # Existente (compatível via @Builder.Default em Cliente.ativo)
            ├── auth/                                                # Existente (inalterado; TestJwtSupport reutilizável)
            └── cliente/
                ├── ClienteEntityAndMigrationTest.java               # Novo: mapeamento ativo, @PrePersist, inativar(), validação e V2 SQL
                ├── ClienteServiceTest.java                          # Novo: testes unitários CRUD, busca, normalização, soft delete e posse
                └── ClienteControllerSecurityAndIsolationTest.java   # Novo: @WebMvcTest com JWT real, 400/401/404 e isolamento A vs B
```

**Structure Decision**: A implementação preserva integralmente o único projeto Maven em `backend/` e os cinco pacotes de domínio existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), espelhando dentro de `cliente/` exatamente a mesma organização de subpacotes adotada no módulo `auth` (`entity`, `repository`, `dto`, `exception`, `service`, `controller`). O módulo `auth` permanece intacto e é consumido apenas por suas APIs públicas (`AuthenticatedUserProvider`, `DomainOwnershipGuard` e `ApiErrorResponse`). A alteração de banco é isolada na nova migration Flyway `V2__adicionar_ativo_cliente.sql` sem tocar na `V1__criar_tabelas_iniciais.sql`.

## Complexity Tracking

Nenhuma violação constitucional identificada e nenhuma nova dependência externa adicionada ao `backend/pom.xml`.
