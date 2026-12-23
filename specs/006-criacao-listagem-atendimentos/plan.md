# Implementation Plan: Criação e Listagem de Atendimentos na Agenda com Isolamento de Domínio

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-21 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/006-criacao-listagem-atendimentos/spec.md`

## Summary

Implementar a base do módulo `agenda` (`POST /atendimentos`, `GET /atendimentos` com filtros opcionais `?data=` ou `?inicio=&fim=`, e `GET /atendimentos/{id}`) no Monólito Modular em `backend/` (card **[S3-01]**), garantindo isolamento estrito de domínio por cabeleireira autenticada e atomicidade na gravação de atendimentos e itens de serviço. A solução reaproveita integralmente o esquema PostgreSQL da `V1__criar_tabelas_iniciais.sql` e as entidades `Atendimento`, `ItemAtendimento` e `StatusAtendimento` sem criar nova migration Flyway; preserva os quatro métodos `[S2-01]` em `AtendimentoRepository` adicionando três consultas JPQL com `JOIN FETCH` e intervalo semiaberto `[início, fimExclusivo)` (compatíveis com `spring.jpa.open-in-view=false` e sem o bug de arredondamento de `LocalTime.MAX` no PostgreSQL); cria DTOs `record` dedicados em `agenda/dto` (`AtendimentoRequest`, `ItemAtendimentoRequest`, `AtendimentoResponse`, `ClienteResumoResponse` e `ItemAtendimentoResponse`) preparados para `[S3-02]`, `[S3-03]` e `[S3-04]`; encapsula a orquestração transacional e a inicialização monetária em `AtendimentoService` reutilizando `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ClienteRepository.findByIdAndUsuarioIdAndAtivoTrue` e `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue`; expõe `AtendimentoController` protegido por JWT e `AtendimentoExceptionHandler` + `InvalidAgendaFilterException` para retornar `400 Bad Request` padronizado (`ApiErrorResponse`); e entrega três suítes de testes automatizados em `src/test/java/com/br/lfp/jujubas/agenda/`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-flyway`, `flyway-database-postgresql`), Jackson 3 (fornecido pelo Spring Boot `4.2.0`), Lombok, PostgreSQL JDBC Driver, `springdoc-openapi-starter-webmvc-ui:3.2.1` (sem novas dependências em `backend/pom.xml`)  
**Storage**: PostgreSQL (Supabase/Neon), versionado via Flyway (`V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql` e `V3__adicionar_ativo_servico.sql` preservadas sem novas migrations), com `spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`  
**Testing**: JUnit 5 + Mockito + Spring Security Test + Spring WebMVC Test (`.\mvnw.cmd test` em `backend/`), cobrindo testes unitários de serviço, `@WebMvcTest` com JWT real e isolamento multi-cabeleireira, e validação de contratos/erros HTTP  
**Target Platform**: JVM 21 (Docker Linux em produção no Render/Koyeb/Oracle Cloud; Windows PowerShell no desenvolvimento local)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Listagens diárias, semanais e gerais respondendo em menos de 1 segundo para históricos típicos de salão (até 5.000 atendimentos por cabeleireira), usando `idx_atendimento_usuario` e consultas únicas com `JOIN FETCH` (zero N+1)  
**Constraints**: Respeitar estritamente os cinco módulos (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`); manter todos os novos artefatos de produção e testes encapsulados em `com.br.lfp.jujubas.agenda`; reutilizar `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ApiErrorResponse`, `ClienteRepository` e `ServicoRepository` sem modificar `auth/`, `cliente/`, `catalogo/` ou `financeiro/`; nunca expor entidades JPA diretamente; forçar `status = AGENDADO` na criação; retornar `401` sem token válido, `400` em validações/filtros/payload/path inválidos e `404` anti-enumeração para referências inexistentes, inativas (na criação) ou de outra cabeleireira  
**Scale/Scope**: Evolução de `AtendimentoRepository`, novos pacotes `agenda/dto`, `agenda/exception`, `agenda/service` e `agenda/controller`, e 3 classes de teste automatizado em `src/test/java/com/br/lfp/jujubas/agenda/`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Operacional Zero & Pragmatismo de MVP** | PASS | PASS | Nenhuma nova dependência, serviço pago ou migration desnecessária; consultas JPQL diretas sem QueryDSL/Specification e reaproveitamento integral das tabelas da `V1`. |
| **2. Stack Obrigatória (Java 21, Spring Boot 3+, Spring Web/Data JPA/Security/Validation, PostgreSQL, Flyway)** | PASS | PASS | Utiliza integralmente a stack já configurada em `backend/pom.xml` (`Spring Boot 4.2.0`, Java 21, Flyway, PostgreSQL, Bean Validation). |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todos os novos artefatos de produção e testes residem exclusivamente em `com.br.lfp.jujubas.agenda` (`repository`, `dto`, `exception`, `service`, `controller`); `auth/`, `cliente/`, `catalogo/` e `financeiro/` permanecem intactos. |
| **3. Flyway + `ddl-auto=validate` + Segredos externos** | PASS | PASS | Tabelas `atendimento` e `item_atendimento` da `V1` já atendem ao schema; `ddl-auto=validate` e `open-in-view=false` preservados, zero segredos no código. |
| **4. Autenticação Stateless & Isolamento por Conta (`usuario_id`)** | PASS | PASS | Todas as rotas `/atendimentos/**` exigem JWT válido pela `SecurityFilterChain`; `AtendimentoService` resolve `usuarioId` exclusivamente via `AuthenticatedUserProvider`, filtra todas as queries por `usuarioId` e valida `clienteId` e cada `servicoId` via `DomainOwnershipGuard.requireOwned` (`404` anti-enumeração). |
| **5. Precisão Monetária (`BigDecimal` / `NUMERIC(10, 2)`), DTOs & Preservação de Histórico** | PASS | PASS | `precoPraticado` copiado de `Servico.precoPadrao` e somado em `valorTotal` com `BigDecimal` escala 2 (`RoundingMode.UNNECESSARY`); endpoints recebem/retornam exclusivamente DTOs `record` sem expor entidades JPA nem `usuarioId`; leituras históricas não filtram `cliente.ativo` nem `servico.ativo`. |
| **5. Ciclo de Vida do Atendimento (`StatusAtendimento`)** | PASS | PASS | Todo atendimento criado é persistido obrigatoriamente com `StatusAtendimento.AGENDADO`, preparando transições (`[S3-03]`) e `anotacoesTecnicas` (`[S3-04]`). |
| **7. Validação e Códigos HTTP Semânticos sem 500** | PASS | PASS | Bean Validation (`@NotNull`, `@NotEmpty`, `@Valid`) + `GlobalSecurityExceptionHandler` + `AtendimentoExceptionHandler` (`InvalidAgendaFilterException`, `MethodArgumentTypeMismatchException`) garantem `201`, `200`, `400`, `401` e `404` padronizados via `ApiErrorResponse`. |

## Project Structure

### Documentation (this feature)

```text
specs/006-criacao-listagem-atendimentos/
├── spec.md                                      # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                          # Checklist de qualidade da especificação
├── plan.md                                      # Este arquivo (/speckit.plan)
├── research.md                                  # Saída da Phase 0 (decisões técnicas)
├── data-model.md                                # Saída da Phase 1 (entidades, DTOs, queries, service)
├── quickstart.md                                # Saída da Phase 1 (guia de validação executável)
├── contracts/
│   └── atendimentos-api.yaml                    # Contrato OpenAPI 3.1 (/atendimentos e /atendimentos/{id})
└── tasks.md                                     # Saída futura (/speckit.tasks - não criado pelo /speckit.plan)
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/
    │   ├── java/com/br/lfp/jujubas/
    │   │   ├── JujubasApplication.java                                  # Existente (inalterado)
    │   │   ├── auth/                                                    # Existente (inalterado; reutiliza AuthenticatedUserProvider, DomainOwnershipGuard, ApiErrorResponse)
    │   │   ├── cliente/                                                 # Existente (inalterado; reutiliza ClienteRepository.findByIdAndUsuarioIdAndAtivoTrue)
    │   │   ├── catalogo/                                                # Existente (inalterado; reutiliza ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue)
    │   │   ├── agenda/
    │   │   │   ├── entity/
    │   │   │   │   ├── Atendimento.java                                 # Existente (inalterada)
    │   │   │   │   ├── ItemAtendimento.java                             # Existente (inalterada)
    │   │   │   │   └── StatusAtendimento.java                           # Existente (inalterada)
    │   │   │   ├── repository/
    │   │   │   │   ├── AtendimentoRepository.java                       # Atualizada: mantém métodos [S2-01] + 3 queries JPQL com JOIN FETCH e intervalo semiaberto
    │   │   │   │   └── ItemAtendimentoRepository.java                   # Existente (inalterada)
    │   │   │   ├── dto/
    │   │   │   │   ├── AtendimentoRequest.java                          # Novo: record de entrada para POST /atendimentos
    │   │   │   │   ├── ItemAtendimentoRequest.java                      # Novo: record de item ({ servicoId }), preparado para [S3-02]
    │   │   │   │   ├── AtendimentoResponse.java                         # Novo: record de saída com cliente resumida e itens
    │   │   │   │   ├── ClienteResumoResponse.java                       # Novo: record resumido da cliente (id, nome, telefone)
    │   │   │   │   └── ItemAtendimentoResponse.java                     # Novo: record de item/serviço vinculado com precoPraticado
    │   │   │   ├── exception/
    │   │   │   │   ├── InvalidAgendaFilterException.java                # Novo: exceção de filtros inconsistentes/conflitantes (400)
    │   │   │   │   └── AtendimentoExceptionHandler.java                 # Novo: @RestControllerAdvice escopado a AtendimentoController (400)
    │   │   │   ├── service/
    │   │   │   │   └── AtendimentoService.java                          # Novo: criação atômica, listagem filtrada, detalhamento e isolamento
    │   │   │   └── controller/
    │   │   │       └── AtendimentoController.java                       # Novo: POST /atendimentos, GET /atendimentos, GET /atendimentos/{id}
    │   │   └── financeiro/                                              # Existente (inalterado)
    │   └── resources/
    │       ├── application.properties                                   # Existente (inalterado)
    │       └── db/migration/
    │           ├── V1__criar_tabelas_iniciais.sql                       # Existente (inalterada)
    │           ├── V2__adicionar_ativo_cliente.sql                      # Existente (inalterada)
    │           └── V3__adicionar_ativo_servico.sql                      # Existente (inalterada)
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java                             # Existente (inalterado)
            ├── domain/DomainEntitiesMappingTest.java                    # Existente (inalterado)
            ├── auth/                                                    # Existente (inalterado; TestJwtSupport reutilizável)
            ├── cliente/                                                 # Existente (inalterado)
            ├── catalogo/                                                # Existente (inalterado)
            └── agenda/
                ├── AtendimentoServiceTest.java                          # Novo: testes unitários de criação, soma monetária, filtros e posse
                ├── AtendimentoControllerSecurityAndIsolationTest.java   # Novo: @WebMvcTest com JWT real, 401/404 e isolamento A vs B
                └── AtendimentoContractAndErrorHandlingTest.java         # Novo: contratos JSON, DTOs, ApiErrorResponse (400/401/404) e zero 500
```

**Structure Decision**: A implementação preserva integralmente o projeto Maven único em `backend/` e os cinco pacotes de domínio existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), espelhando dentro de `agenda/` a exata organização de subpacotes adotada nos módulos `cliente` e `catalogo` (`entity`, `repository`, `dto`, `exception`, `service`, `controller`) e nos testes (`src/test/java/com/br/lfp/jujubas/agenda/`). Os módulos `auth`, `cliente`, `catalogo` e `financeiro` permanecem inalterados e nenhuma nova migration Flyway é adicionada.

## Complexity Tracking

Nenhuma violação constitucional identificada, nenhuma nova dependência adicionada ao `backend/pom.xml` e nenhuma nova migration Flyway necessária.
