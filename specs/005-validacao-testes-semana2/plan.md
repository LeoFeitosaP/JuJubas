# Implementation Plan: Validação e Bateria de Testes dos Fluxos da Semana 2

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-15 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/005-validacao-testes-semana2/spec.md`

## Summary

Consolidar e validar de ponta a ponta os módulos da Semana 2 (`auth`, `cliente` e `catalogo`) no backend em `backend/` (card **[S2-04]**) por meio de quatro frentes integradas: (1) configuração completa do **OpenAPI 3 / Swagger UI** reutilizando `springdoc-openapi-starter-webmvc-ui:3.2.1` já presente no `pom.xml`, com `OpenApiConfig` (`bearerAuth` JWT) em `com.br.lfp.jujubas.auth.security`, anotações não invasivas nos controllers `AuthController`, `ClienteController` e `ServicoController`, e dupla proteção por `OPENAPI_PUBLIC` no `application.properties` e `SecurityConfig`; (2) criação da coleção versionada **Postman Collection v2.1** (importável em Postman e Insomnia) e template de ambiente em `backend/docs/postman/` integralmente parametrizados por variáveis e sem segredos fixos; (3) revisão e endurecimento do `GlobalSecurityExceptionHandler` em `auth/exception/` para cobrir todas as exceções Web/MVC e de validação (`400`, `401`, `403`, `404`, `405`, `409`, `415`) via `ApiErrorResponse` com zero `500 Internal Server Error`; e (4) expansão da bateria automatizada de testes integrados espelhando exatamente os pacotes modulares existentes (`auth`, `cliente`, `catalogo`) em `src/test/java/com/br/lfp/jujubas/`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `spring-boot-starter-validation`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `spring-security-oauth2-jose`), Jackson 3 (`tools.jackson.databind.ObjectMapper`), Lombok, PostgreSQL JDBC Driver, `springdoc-openapi-starter-webmvc-ui:3.2.1` (já declarado em `backend/pom.xml`, sem novas dependências)  
**Storage**: PostgreSQL (Supabase/Neon) versionado via Flyway (`V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql`, `V3__adicionar_ativo_servico.sql`) com `spring.jpa.hibernate.ddl-auto=validate` (sem alterações de schema ou novas migrations)  
**Testing**: JUnit 5 + Mockito + Spring Security Test + Spring WebMVC Test (`.\mvnw.cmd test` em `backend/`), além de coleção Postman Collection v2.1 (compatível com Postman/Insomnia) e validação interativa via Swagger UI  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento local)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Execução rápida e determinística da suíte automatizada (`.\mvnw.cmd test` sem dependência de Docker/banco externo) e geração imediata da especificação OpenAPI quando `OPENAPI_PUBLIC=true`  
**Constraints**: Respeitar estritamente os cinco domínios existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`) sem criar módulos extras; espelhar os pacotes modulares em `src/test/java/`; preservar contratos já validados em `[S2-01]`, `[S2-02]` e `[S2-03]`; garantir zero `500 Internal Server Error` e zero exposição de entidades JPA, stack traces ou segredos fixos nos arquivos versionados  
**Scale/Scope**: 1 classe nova de configuração (`OpenApiConfig`), ajustes pontuais em `application.properties`, `SecurityConfig`, `GlobalSecurityExceptionHandler` e nos 3 controllers da Semana 2 (`AuthController`, `ClienteController`, `ServicoController`), 2 arquivos de coleção/ambiente em `backend/docs/postman/` e 4 novas classes de teste automatizado distribuídas em `src/test/java/com/br/lfp/jujubas/{auth,cliente,catalogo}/`

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Operacional Zero & Pragmatismo de MVP** | PASS | PASS | Reutiliza `springdoc-openapi-starter-webmvc-ui:3.2.1` já existente no `pom.xml` e formato aberto Postman Collection v2.1; zero serviços pagos ou dependências extras. |
| **2. Stack Obrigatória (Java 21, Spring Boot 3+, Web/JPA/Security/Validation, PostgreSQL, Flyway)** | PASS | PASS | Opera integralmente sobre a stack configurada em `backend/pom.xml` (`Spring Boot 4.2.0`, Java 21, Spring WebMVC, Security, Validation, JPA, Flyway, PostgreSQL). |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | `OpenApiConfig` fica em `auth/security/`, endurecimento de erros em `auth/exception/`, documentação dos endpoints diretamente nos respectivos controllers e testes espelhando exatamente `auth/`, `cliente/` e `catalogo/`; `agenda/` e `financeiro/` intactos. |
| **3. Flyway + `ddl-auto=validate` + Segredos externos** | PASS | PASS | Nenhuma alteração em `V1`–`V3` ou `ddl-auto=validate`; coleção Postman e testes contêm zero senhas reais, tokens fixos ou strings de conexão de produção. |
| **4. Autenticação Stateless & Isolamento por Conta (`usuario_id`)** | PASS | PASS | Swagger UI e `OPENAPI_PUBLIC` nunca relaxam proteção JWT em `/auth/me`, `/clientes/**` ou `/servicos/**`; testes automatizados e coleção validam estritamente isolamento Cabeleireira A vs B (`404` anti-enumeração). |
| **5. DTOs e Preservação de Contratos Validados** | PASS | PASS | Contratos JSON `camelCase` (`AuthResponse`, `UsuarioProfileResponse`, `ClienteResponse`, `ServicoResponse`, `ApiErrorResponse`) mantidos sem alteração estrutural; testes validam ausência de campos JPA/internos. |
| **7. Validação, Códigos HTTP Semânticos sem `500` e Qualidade** | PASS | PASS | `GlobalSecurityExceptionHandler` revisado para cobrir `400`, `401`, `403`, `404`, `405`, `409` e `415` com `ApiErrorResponse`, validado ponta a ponta sem nenhum `500`. |

## Project Structure

### Documentation (this feature)

```text
specs/005-validacao-testes-semana2/
├── plan.md                                      # Este arquivo (/speckit.plan)
├── research.md                                  # Saída da Phase 0 (decisões técnicas)
├── data-model.md                                # Saída da Phase 1 (contratos DTO, matriz de erros, esquema OpenAPI e coleção)
├── quickstart.md                                # Saída da Phase 1 (guia executável de validação)
├── contracts/
│   ├── semana2-validation-api.yaml              # Contrato OpenAPI 3.1 consolidado da Semana 2
│   └── postman-collection-contract.md           # Contrato detalhado da coleção Postman/Insomnia e variáveis
└── tasks.md                                     # Saída futura (/speckit.tasks - não criado pelo /speckit.plan)
```

### Source Code (repository root)

```text
backend/
├── docs/
│   └── postman/
│       ├── software-da-juju-semana2.postman_collection.json   # Nova: coleção Postman v2.1 (Auth, Clientes, Catálogo, Isolamento A vs B)
│       └── software-da-juju-local.postman_environment.json   # Nova: template de ambiente parametrizado (sem segredos)
└── src/
    ├── main/
    │   ├── java/com/br/lfp/jujubas/
    │   │   ├── JujubasApplication.java                              # Existente (inalterado)
    │   │   ├── auth/
    │   │   │   ├── controller/AuthController.java                   # Atualizado: anotações OpenAPI (@Tag, @Operation, @SecurityRequirement em /me)
    │   │   │   ├── exception/GlobalSecurityExceptionHandler.java    # Atualizado: handlers 400/403/404/405/415 via ApiErrorResponse (zero 500)
    │   │   │   └── security/
    │   │   │       ├── OpenApiConfig.java                           # Novo: configuração OpenAPI 3 + esquema bearerAuth (JWT)
    │   │   │       └── SecurityConfig.java                          # Atualizado: garante match completo de /v3/api-docs quando openapiPublic=true
    │   │   ├── cliente/
    │   │   │   └── controller/ClienteController.java                # Atualizado: anotações OpenAPI (@Tag, @Operation, @SecurityRequirement)
    │   │   ├── catalogo/
    │   │   │   └── controller/ServicoController.java                # Atualizado: anotações OpenAPI (@Tag, @Operation, @SecurityRequirement)
    │   │   ├── agenda/                                              # Existente (inalterado)
    │   │   └── financeiro/                                          # Existente (inalterado)
    │   └── resources/
    │       ├── application.properties                               # Atualizado: springdoc.api-docs/swagger-ui controlados por OPENAPI_PUBLIC
    │       └── db/migration/                                        # Existente V1, V2, V3 (inalteradas)
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java                         # Existente (inalterado)
            ├── domain/DomainEntitiesMappingTest.java                # Existente (inalterado)
            ├── auth/
            │   ├── ...                                              # Existentes [S2-01] (preservados; TestJwtSupport reutilizado)
            │   ├── OpenApiSecurityAndGlobalErrorHandlingTest.java   # Novo: gating OPENAPI_PUBLIC e matriz completa de exceções sem 500
            │   └── Semana2EndToEndIntegrationTest.java              # Novo: suíte ponta a ponta Auth -> Clientes -> Catálogo + Isolamento A vs B
            ├── cliente/
            │   ├── ...                                              # Existentes [S2-02] (preservados)
            │   └── ClienteContractAndErrorHandlingTest.java         # Novo: contratos DTO, erros HTTP e zero 500 no módulo cliente
            └── catalogo/
                ├── ...                                              # Existentes [S2-03] (preservados)
                └── ServicoContractAndErrorHandlingTest.java         # Novo: contratos DTO, erros HTTP e zero 500 no módulo catalogo
```

**Structure Decision**: A entrega preserva integralmente o projeto Maven único em `backend/` e a separação nos cinco domínios do monólito modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Como `OpenApiConfig` e `GlobalSecurityExceptionHandler` são responsabilidades transversais de segurança e tratamento global de API já centralizadas no módulo `auth`, permanecem em `auth/security/` e `auth/exception/` sem introduzir pacotes raiz paralelos. A coleção versionada fica isolada em `backend/docs/postman/` e todas as novas classes de teste automatizado espelham exatamente os pacotes existentes `auth`, `cliente` e `catalogo` em `backend/src/test/java/com/br/lfp/jujubas/`.

## Complexity Tracking

Nenhuma violação constitucional identificada e nenhuma nova dependência externa adicionada ao `backend/pom.xml`.
