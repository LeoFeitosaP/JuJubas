---
description: "Lista de tarefas executáveis para implementação do card [S2-04] — Validação e Bateria de Testes dos Fluxos da Semana 2 (Auth, Clientes e Catálogo de Serviços)"
---

# Tasks: Validação e Bateria de Testes dos Fluxos da Semana 2

**Input**: Design documents from `/specs/005-validacao-testes-semana2/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/semana2-validation-api.yaml`, `contracts/postman-collection-contract.md`, `quickstart.md`

**Tests**: Testes automatizados de integração, contratos DTO, segurança e tratamento global de erros são entregáveis centrais deste card (`spec.md` FR-007 a FR-014 e SC-003 a SC-005) e acompanham as histórias de usuário correspondentes.

**Organization**: As tarefas estão organizadas por história de usuário em ordem de prioridade (P1 → P2) para permitir implementação e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`) — utilizado exclusivamente nas fases de User Story
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Configurações e migrations**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`
- **Coleção Postman/Insomnia**: `backend/docs/postman/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Verificação da fronteira modular existente, confirmação das dependências já declaradas e preparação da pasta para artefatos da coleção de validação.

- [X] T001 Verificar a integridade da estrutura modular de `backend/src/main/java/com/br/lfp/jujubas/` (`agenda`, `auth`, `catalogo`, `cliente`, `financeiro`), confirmar a dependência `springdoc-openapi-starter-webmvc-ui:3.2.1` já presente em `backend/pom.xml` (sem adicionar novas dependências) e preservar inalteradas `V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql` e `V3__adicionar_ativo_servico.sql` em `backend/src/main/resources/db/migration/`
- [X] T002 [P] Preparar a estrutura de diretório `backend/docs/postman/` alinhada ao contrato em `specs/005-validacao-testes-semana2/contracts/postman-collection-contract.md` e `specs/005-validacao-testes-semana2/data-model.md`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Baseline executável da suíte atual e auditoria inicial dos componentes transversais de segurança e erro global antes de implementar as histórias de usuário.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 Executar a suíte baseline (`.\mvnw.cmd test` em `backend/`) e auditar `backend/src/main/java/com/br/lfp/jujubas/auth/dto/ApiErrorResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/exception/GlobalSecurityExceptionHandler.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` frente à matriz de erros e segurança em `specs/005-validacao-testes-semana2/data-model.md` (depende de T001)

**Checkpoint**: Fundação validada — a implementação das histórias de usuário pode começar.

---

## Phase 3: User Story 1 - Validação Automatizada Ponta a Ponta dos Fluxos da Semana 2 e Isolamento de Domínio (Priority: P1) 🎯 MVP

**Goal**: Garantir uma suíte automatizada e reproduzível que valide ponta a ponta os fluxos felizes de Acesso/Conta, Clientes e Catálogo de Serviços, todos os cenários obrigatórios de erro, a limpeza dos contratos DTO e o isolamento estrito entre duas cabeleireiras distintas (A e B).

**Independent Test**: Executar a classe `Semana2EndToEndIntegrationTest` via `.\mvnw.cmd -Dtest=Semana2EndToEndIntegrationTest test` em `backend/`, comprovando fluxos sequenciais completos (login → `/auth/me` → CRUD de Clientes → CRUD de Serviços), rejeições semânticas (`400`, `401`, `404`), ausência de vazamento de entidades/stack traces e bloqueio cruzado A vs B com zero erros `500`.

### Implementation & Tests for User Story 1

- [X] T004 [US1] Criar `Semana2EndToEndIntegrationTest` em `backend/src/test/java/com/br/lfp/jujubas/auth/Semana2EndToEndIntegrationTest.java` (`@WebMvcTest` integrando `AuthController`, `ClienteController` e `ServicoController` com `SecurityConfig`, `JwtService`, `GlobalSecurityExceptionHandler`, `AuthService`, `ClienteService`, `ServicoService`, `ClienteExceptionHandler` e `ServicoExceptionHandler` reais e repositórios em memória) cobrindo o fluxo feliz ponta a ponta (login → `/auth/me` → CRUD e busca de Clientes → CRUD e filtros de Serviços) e validando os contratos DTO e campos proibidos em `specs/005-validacao-testes-semana2/data-model.md` (`AuthResponse.accessToken`, `AuthResponse.tokenType`, `AuthResponse.expiresInSeconds`, `AuthResponse.usuario`, `UsuarioProfileResponse.id`, `UsuarioProfileResponse.nome`, `UsuarioProfileResponse.email`, `UsuarioProfileResponse.criadoEm`, `ClienteResponse.id`, `ClienteResponse.nome`, `ClienteResponse.telefone`, `ClienteResponse.dataNascimento`, `ClienteResponse.observacoesGerais`, `ServicoResponse.id`, `ServicoResponse.categoria`, `ServicoResponse.nomeVariacao`, `ServicoResponse.precoPadrao`, `ServicoResponse.diasRecorrencia`) (depende de T003)
- [X] T005 [US1] Adicionar em `backend/src/test/java/com/br/lfp/jujubas/auth/Semana2EndToEndIntegrationTest.java` os cenários obrigatórios de erro nos módulos `auth`, `cliente` e `catalogo` (`401` para token ausente, malformado, assinatura inválida, expirado e credenciais inválidas; `400` para payloads inválidos de `LoginRequest`, `ClienteRequest` e `ServicoRequest` e JSON malformado; `404` para IDs inexistentes ou inativados), validando `ApiErrorResponse` (`ApiErrorResponse.timestamp`, `ApiErrorResponse.status`, `ApiErrorResponse.error`, `ApiErrorResponse.message`, `ApiErrorResponse.path`, `ApiErrorResponse.fieldErrors`) conforme `specs/005-validacao-testes-semana2/data-model.md` e garantindo zero `500` (depende de T004)
- [X] T006 [US1] Adicionar em `backend/src/test/java/com/br/lfp/jujubas/auth/Semana2EndToEndIntegrationTest.java` a bateria ponta a ponta de isolamento estrito entre Cabeleireira A e Cabeleireira B (listagem, busca, filtragem por categoria, detalhamento, edição e inativação cruzada retornando `404` anti-enumeração sem alterar registros de B nem vazar `usuarioId`, `ativo` ou `senhaHash`) (depende de T004)

**Checkpoint**: User Story 1 funcional e testável de forma independente como incremento MVP de validação automatizada da Semana 2.

---

## Phase 4: User Story 2 - Revisão e Consolidação do Tratamento Global de Erros Sem Falhas Internas (Priority: P1)

**Goal**: Endurecer o tratamento global de exceções para que qualquer entrada malformada, parâmetro incompatível ou ausente, método/tipo de mídia não suportado, rota desconhecida ou violação de integridade retorne `ApiErrorResponse` padronizado com código HTTP semântico e zero `500 Internal Server Error`.

**Independent Test**: Executar `OpenApiSecurityAndGlobalErrorHandlingTest`, `ClienteContractAndErrorHandlingTest` e `ServicoContractAndErrorHandlingTest` em `backend/`, validando respostas `400`, `401`, `403`, `404`, `405`, `409` e `415` com estrutura `ApiErrorResponse` íntegra, zero stack traces expostos e zero `500`.

### Implementation & Tests for User Story 2

- [X] T007 [US2] Revisar e endurecer `GlobalSecurityExceptionHandler` em `backend/src/main/java/com/br/lfp/jujubas/auth/exception/GlobalSecurityExceptionHandler.java` adicionando handlers específicos para `MethodArgumentTypeMismatchException` (`400`), `MissingServletRequestParameterException` (`400`), `ConstraintViolationException` (`400`), `AccessDeniedException` (`403`), `NoResourceFoundException` e `NoHandlerFoundException` (`404`), `HttpRequestMethodNotSupportedException` (`405`) e `HttpMediaTypeNotSupportedException` (`415`), retornando sempre `ApiErrorResponse` (`ApiErrorResponse.timestamp`, `ApiErrorResponse.status`, `ApiErrorResponse.error`, `ApiErrorResponse.message`, `ApiErrorResponse.path`, `ApiErrorResponse.fieldErrors`) conforme `specs/005-validacao-testes-semana2/data-model.md`, preservando `ClienteExceptionHandler` e `ServicoExceptionHandler` inalterados (depende de T003)
- [X] T008 [P] [US2] Criar `ClienteContractAndErrorHandlingTest` em `backend/src/test/java/com/br/lfp/jujubas/cliente/ClienteContractAndErrorHandlingTest.java` cobrindo erros HTTP semânticos (`400` JSON malformado, validação de `ClienteRequest.nome`, `ClienteRequest.telefone`, `ClienteRequest.dataNascimento` e ID não numérico; `401` token ausente/expirado/adulterado; `404` inexistente/inativo/cruzado; `405` método não suportado; `415` `Content-Type` inválido), aderência ao contrato `ClienteResponse` (`ClienteResponse.id`, `ClienteResponse.nome`, `ClienteResponse.telefone`, `ClienteResponse.dataNascimento`, `ClienteResponse.observacoesGerais`) em `specs/005-validacao-testes-semana2/data-model.md` e zero `500` (depende de T007)
- [X] T009 [P] [US2] Criar `ServicoContractAndErrorHandlingTest` em `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoContractAndErrorHandlingTest.java` cobrindo erros HTTP semânticos (`400` JSON malformado, validação de `ServicoRequest.categoria`, `ServicoRequest.nomeVariacao`, `ServicoRequest.precoPadrao`, `ServicoRequest.diasRecorrencia` e ID não numérico; `401` token ausente/expirado/adulterado; `404` inexistente/inativo/cruzado; `405` método não suportado; `415` `Content-Type` inválido), aderência ao contrato `ServicoResponse` (`ServicoResponse.id`, `ServicoResponse.categoria`, `ServicoResponse.nomeVariacao`, `ServicoResponse.precoPadrao`, `ServicoResponse.diasRecorrencia`) em `specs/005-validacao-testes-semana2/data-model.md` e zero `500` (depende de T007)
- [X] T010 [P] [US2] Criar `OpenApiSecurityAndGlobalErrorHandlingTest` em `backend/src/test/java/com/br/lfp/jujubas/auth/OpenApiSecurityAndGlobalErrorHandlingTest.java` validando todos os mapeamentos globais do `GlobalSecurityExceptionHandler` (`400` tipo inválido, parâmetro ausente, constraint violation e JSON malformado; `401`; `403` `AccessDeniedException`; `404` rota inexistente e recurso ausente; `405`; `409` `DataIntegrityViolationException`; `415`) via `ApiErrorResponse` conforme `specs/005-validacao-testes-semana2/data-model.md` e zero `500` (depende de T007)

**Checkpoint**: User Stories 1 e 2 completas e verificáveis independentemente — contratos ponta a ponta e tratamento global de erros sem `500` consolidados.

---

## Phase 5: User Story 3 - Documentação Interativa com Autenticação Portadora para Exploração e Teste (Priority: P2)

**Goal**: Configurar `springdoc-openapi` (OpenAPI 3 / Swagger UI) para os módulos `auth`, `cliente` e `catalogo` com esquema `bearerAuth` (JWT), mantendo exposição pública estritamente condicionada a `OPENAPI_PUBLIC` sem relaxar autenticação das rotas de negócio.

**Independent Test**: Executar `OpenApiSecurityAndGlobalErrorHandlingTest` em `backend/` cobrindo geração do `/v3/api-docs` e acesso a `/swagger-ui/**` sob `OPENAPI_PUBLIC=true` e `OPENAPI_PUBLIC=false`, além da verificação interativa via Swagger UI conforme Cenário 2 de `specs/005-validacao-testes-semana2/quickstart.md`.

### Implementation & Tests for User Story 3

- [X] T011 [P] [US3] Criar `OpenApiConfig` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/OpenApiConfig.java` definindo `OpenAPI` (`Info` e `SecurityScheme` `bearerAuth` HTTP Bearer JWT) conforme `specs/005-validacao-testes-semana2/data-model.md` e `specs/005-validacao-testes-semana2/contracts/semana2-validation-api.yaml` (depende de T003)
- [X] T012 [P] [US3] Configurar `springdoc.api-docs.enabled=${OPENAPI_PUBLIC:false}`, `springdoc.swagger-ui.enabled=${OPENAPI_PUBLIC:false}` e `springdoc.swagger-ui.persist-authorization=true` em `backend/src/main/resources/application.properties` e garantir a liberação condicional explícita de `/v3/api-docs`, `/v3/api-docs/**`, `/swagger-ui/**` e `/swagger-ui.html` apenas quando `authProperties.openapiPublic()` for `true` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` conforme matriz `OPENAPI_PUBLIC` em `specs/005-validacao-testes-semana2/data-model.md` (depende de T003)
- [X] T013 [P] [US3] Adicionar anotações OpenAPI (`@Tag`, `@Operation`, `@ApiResponses`, e `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)` somente em `GET /auth/me`) em `backend/src/main/java/com/br/lfp/jujubas/auth/controller/AuthController.java` preservando integralmente rotas e contratos em `specs/005-validacao-testes-semana2/contracts/semana2-validation-api.yaml` (depende de T011)
- [X] T014 [P] [US3] Adicionar anotações OpenAPI (`@Tag`, `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`, `@Operation`, `@Parameter`, `@ApiResponses`) em `backend/src/main/java/com/br/lfp/jujubas/cliente/controller/ClienteController.java` preservando integralmente rotas e contratos em `specs/005-validacao-testes-semana2/contracts/semana2-validation-api.yaml` (depende de T011)
- [X] T015 [P] [US3] Adicionar anotações OpenAPI (`@Tag`, `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`, `@Operation`, `@Parameter`, `@ApiResponses`) em `backend/src/main/java/com/br/lfp/jujubas/catalogo/controller/ServicoController.java` preservando integralmente rotas e contratos em `specs/005-validacao-testes-semana2/contracts/semana2-validation-api.yaml` (depende de T011)
- [X] T016 [US3] Complementar `backend/src/test/java/com/br/lfp/jujubas/auth/OpenApiSecurityAndGlobalErrorHandlingTest.java` validando `OpenApiConfig` (`bearerAuth` JWT, metadados e anotações de segurança nos 3 controllers) e a política de acesso de `/v3/api-docs` e `/swagger-ui/**` sob `OPENAPI_PUBLIC=true` e `OPENAPI_PUBLIC=false`, comprovando que `/auth/me`, `/clientes` e `/servicos` permanecem protegidos (`401` sem token) em ambos os modos (depende de T010, T011, T012, T013, T014, T015)

**Checkpoint**: User Story 3 funcional — Swagger UI com Bearer JWT habilitado sob demanda e devidamente bloqueado em modo produção.

---

## Phase 6: User Story 4 - Coleção Versionada e Parametrizada de Cenários de Validação (Priority: P2)

**Goal**: Disponibilizar coleção Postman Collection v2.1 (compatível com Postman e Insomnia) e template de ambiente parametrizado por variáveis externas sem segredos fixos cobrindo todos os fluxos de `auth`, `cliente`, `catalogo` e isolamento A vs B.

**Independent Test**: Validar sintaxe JSON, conformidade com o schema Postman v2.1, presença de todas as requisições/asserções contratuais e ausência absoluta de segredos ou URLs produtivas fixas em `backend/docs/postman/`, além do fluxo de importação e execução descrito no Cenário 3 de `specs/005-validacao-testes-semana2/quickstart.md`.

### Implementation for User Story 4

- [X] T017 [P] [US4] Criar o template de ambiente parametrizado sem segredos em `backend/docs/postman/software-da-juju-local.postman_environment.json` declarando todas as variáveis de `specs/005-validacao-testes-semana2/data-model.md` (`baseUrl`, `emailA`, `senhaA`, `emailB`, `senhaB`, `token`, `tokenA`, `tokenB`, `clienteId`, `clienteIdB`, `servicoId`, `servicoIdB`) com valores seguros/vazios (depende de T002)
- [X] T018 [P] [US4] Criar a coleção Postman Collection v2.1 em `backend/docs/postman/software-da-juju-semana2.postman_collection.json` estruturada nas 4 pastas (`01 - Auth`, `02 - Clientes`, `03 - Catálogo de Serviços`, `04 - Isolamento de Domínio`) com scripts `pm.test`, captura dinâmica de tokens e IDs, verificação de ausência de `500` e conformidade integral com `specs/005-validacao-testes-semana2/contracts/postman-collection-contract.md` e `specs/005-validacao-testes-semana2/contracts/semana2-validation-api.yaml` (depende de T002)
- [X] T019 [US4] Validar o JSON, a aderência ao schema Postman Collection v2.1, a cobertura de 100% das requisições contratuais e a ausência de credenciais, tokens ou URLs de produção fixos em `backend/docs/postman/software-da-juju-semana2.postman_collection.json` e `backend/docs/postman/software-da-juju-local.postman_environment.json` (depende de T017, T018)

**Checkpoint**: User Story 4 completa — coleção Postman/Insomnia pronta para execução manual ou automatizada com segurança.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Validação final integrada de toda a suíte, auditoria da arquitetura modular e confirmação de todos os cenários do `quickstart.md` e critérios de aceitação.

- [X] T020 Executar a bateria automatizada completa (`.\mvnw.cmd test` em `backend/`) confirmando 100% de aprovação em todas as suítes (`auth`, `cliente`, `catalogo`, `domain`) sem regressões e com zero `500` (depende de T006, T008, T009, T016)
- [X] T021 [P] Executar a auditoria de arquitetura modular em `backend/src/main/java/com/br/lfp/jujubas/` (`agenda`, `auth`, `catalogo`, `cliente`, `financeiro`), espelhamento de testes em `backend/src/test/java/com/br/lfp/jujubas/` e higiene de segredos em `backend/docs/postman/` e `backend/src/test/` conforme Cenário 5 de `specs/005-validacao-testes-semana2/quickstart.md` (depende de T019, T020)
- [X] T022 Executar a revisão final contra todos os cenários de `specs/005-validacao-testes-semana2/quickstart.md` e critérios de aceitação de `specs/005-validacao-testes-semana2/spec.md`, confirmando conclusão integral do card `[S2-04]` (depende de T020, T021)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — inicia imediatamente (`T001` e `T002` podem rodar em paralelo).
- **Foundational (Phase 2)**: Depende de `T001` — bloqueia as histórias de usuário (`T003`).
- **User Story 1 (Phase 3 - P1)**: Depende de `T003` (`T004` → `T005`, `T006`).
- **User Story 2 (Phase 4 - P1)**: Depende de `T003` (`T007` → `T008`, `T009`, `T010` em paralelo).
- **User Story 3 (Phase 5 - P2)**: Depende de `T003` (`T011` e `T012` em paralelo; `T013`, `T014`, `T015` em paralelo após `T011`; `T016` após `T010`–`T015`).
- **User Story 4 (Phase 6 - P2)**: Depende apenas de `T002` (`T017` e `T018` em paralelo → `T019`), podendo avançar em paralelo às fases de backend.
- **Polish (Phase 7)**: Depende da conclusão de todas as histórias desejadas (`T020` → `T021` → `T022`).

### User Story Dependencies

- **US1 (P1)**: Independente após Foundational; entrega a validação automatizada ponta a ponta do MVP da Semana 2.
- **US2 (P1)**: Independente após Foundational; consolida `GlobalSecurityExceptionHandler` e suas suítes de erro por módulo (`cliente`, `catalogo`, `auth`).
- **US3 (P2)**: Independente na camada de configuração/controllers (`T011`–`T015`); a validação combinada em `OpenApiSecurityAndGlobalErrorHandlingTest` (`T016`) integra-se após `T010`.
- **US4 (P2)**: Totalmente independente das alterações Java (`T017`–`T019`), guiada diretamente pelos contratos OpenAPI e Postman já fechados na Phase 1.

---

## Parallel Examples

### Parallel Example: User Story 2 (Testes de Contrato e Erro por Módulo)

```text
Após concluir T007 (GlobalSecurityExceptionHandler):
- T008 [P] [US2] ClienteContractAndErrorHandlingTest em backend/src/test/java/com/br/lfp/jujubas/cliente/ClienteContractAndErrorHandlingTest.java
- T009 [P] [US2] ServicoContractAndErrorHandlingTest em backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoContractAndErrorHandlingTest.java
- T010 [P] [US2] OpenApiSecurityAndGlobalErrorHandlingTest (erros globais) em backend/src/test/java/com/br/lfp/jujubas/auth/OpenApiSecurityAndGlobalErrorHandlingTest.java
```

### Parallel Example: User Story 3 (OpenAPI e Anotações nos Controllers)

```text
Após T003:
- T011 [P] [US3] OpenApiConfig em backend/src/main/java/com/br/lfp/jujubas/auth/security/OpenApiConfig.java
- T012 [P] [US3] application.properties + SecurityConfig para OPENAPI_PUBLIC

Após T011:
- T013 [P] [US3] Anotações OpenAPI em AuthController.java
- T014 [P] [US3] Anotações OpenAPI em ClienteController.java
- T015 [P] [US3] Anotações OpenAPI em ServicoController.java
```

### Parallel Example: User Story 4 (Coleção e Ambiente Postman/Insomnia)

```text
Após T002:
- T017 [P] [US4] software-da-juju-local.postman_environment.json em backend/docs/postman/
- T018 [P] [US4] software-da-juju-semana2.postman_collection.json em backend/docs/postman/
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir Phase 1 (`T001`–`T002`) e Phase 2 (`T003`).
2. Implementar Phase 3 (`T004`–`T006` — `Semana2EndToEndIntegrationTest`).
3. **STOP and VALIDATE**: Executar `.\mvnw.cmd -Dtest=Semana2EndToEndIntegrationTest test` e confirmar que todo o núcleo da Semana 2 (fluxos felizes, erros obrigatórios e isolamento A vs B) passa de forma reproduzível.

### Incremental Delivery

1. **Setup + Foundational (`T001`–`T003`)** → baseline validada.
2. **US1 (`T004`–`T006`)** → validação ponta a ponta automatizada (MVP).
3. **US2 (`T007`–`T010`)** → tratamento global de erros endurecido e auditado com zero `500`.
4. **US3 (`T011`–`T016`)** → Swagger UI / OpenAPI com Bearer Auth protegido por `OPENAPI_PUBLIC`.
5. **US4 (`T017`–`T019`)** → coleção Postman v2.1 e ambiente template sem segredos.
6. **Polish (`T020`–`T022`)** → suíte completa verde, auditoria modular e validação de quickstart concluída.

---

## Notes

- `[P]` indica tarefas executáveis em paralelo (arquivos distintos e sem bloqueio entre si).
- `[US1]`–`[US4]` vinculam cada tarefa diretamente às histórias de usuário de `specs/005-validacao-testes-semana2/spec.md`.
- Todas as validações de contrato DTO e matriz de exceções referenciam `specs/005-validacao-testes-semana2/data-model.md` como fonte canônica.
- Nunca versionar senhas reais, tokens JWT fixos ou URLs/credenciais de banco de produção em `backend/docs/postman/` ou `backend/src/test/`.
