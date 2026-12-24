---
description: "Lista de tarefas executáveis para implementação do card [S4-03] — CRUD completo de Despesas do Salão no módulo financeiro com isolamento de domínio por cabeleireira"
---

# Tasks: CRUD Completo de Despesas do Salão com Isolamento de Domínio

**Input**: Design documents from `/specs/012-crud-despesas-isolamento/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/despesas-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `financeiro` (`repository`, `service`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-016 e Definition of Done) e precedem a implementação nas histórias de usuário.

**Organization**: As tarefas estão agrupadas por história de usuário (`US1` a `US5`) para permitir implementação, teste e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`, `US5`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`
- **Collection e environment Postman**: `backend/docs/postman/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência das classes existentes nos módulos `financeiro` e `auth` e auditoria das fronteiras do Monólito Modular e do schema Flyway antes da implementação do CRUD de despesas.

- [X] T001 Verificar a aderência das classes existentes `backend/src/main/java/com/br/lfp/jujubas/financeiro/entity/Despesa.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/DomainOwnershipGuard.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/exception/GlobalSecurityExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/dto/ApiErrorResponse.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/OpenApiConfig.java` às definições canônicas de `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.id`, `Despesa.usuario`, `Despesa.descricao`, `Despesa.valor`, `Despesa.data`, `Despesa.categoria`, `Usuario.id`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/entity/Despesa.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/`, `backend/src/main/java/com/br/lfp/jujubas/agenda/` e as suítes existentes em `backend/src/test/java/com/br/lfp/jujubas/` (`DomainEntitiesMappingTest` e `MultiTenantDomainIsolationTest`)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Criação da exceção de filtro inválido e dos DTOs dedicados de entrada e saída do módulo `financeiro`, garantindo desacoplamento total da entidade JPA `Despesa`.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Criar a exceção `InvalidDespesaFilterException` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/InvalidDespesaFilterException.java` conforme `specs/012-crud-despesas-isolamento/data-model.md` e `specs/012-crud-despesas-isolamento/research.md` (R6)
- [X] T004 [P] Criar o record de entrada `DespesaRequest` com Bean Validation em `backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/DespesaRequest.java` conforme as definições canônicas de `specs/012-crud-despesas-isolamento/data-model.md` (`DespesaRequest.descricao`, `DespesaRequest.valor`, `DespesaRequest.data`, `DespesaRequest.categoria`) e `specs/012-crud-despesas-isolamento/research.md` (R2, R3)
- [X] T005 [P] Criar o record de saída `DespesaResponse` com método fábrica `from(Despesa)` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/DespesaResponse.java` conforme as definições canônicas de `specs/012-crud-despesas-isolamento/data-model.md` (`DespesaResponse.id`, `DespesaResponse.descricao`, `DespesaResponse.valor`, `DespesaResponse.data`, `DespesaResponse.categoria`)

**Checkpoint**: Exceção e DTOs dedicados prontos — as histórias de usuário podem iniciar.

---

## Phase 3: User Story 1 - Registro de Nova Despesa Operacional no Domínio da Cabeleireira (Priority: P1) 🎯 MVP

**Goal**: Expor `POST /despesas` permitindo registrar uma nova despesa vinculada automaticamente à cabeleireira autenticada via JWT (ignorando qualquer `usuarioId` externo), com precisão monetária em `BigDecimal`, retorno `201 Created` + header `Location` e validação padronizada `400 Bad Request` para entradas inválidas.

**Independent Test**: Executar `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` validando criação com sucesso (`201 Created`, header `Location`, escala `2` em `BigDecimal`, `trim()` em `descricao`/`categoria`, ausência de `usuario`/`usuarioId` no JSON), ignorando `usuarioId` forjado e rejeitando payloads inválidos (`400 Bad Request` com `fieldErrors`) ou JSON malformado.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US1**

- [X] T006 [P] [US1] Criar `DespesaServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/DespesaServiceTest.java` cobrindo `criar(DespesaRequest)` com vínculo via `AuthenticatedUserProvider.getCurrentUserReference()`, `trim()` em texto e normalização `setScale(2, RoundingMode.UNNECESSARY)` em `BigDecimal` (depende de T004, T005)
- [X] T007 [P] [US1] Criar `DespesaControllerSecurityAndIsolationTest` (`@WebMvcTest(controllers = DespesaController.class)`) em `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java` cobrindo `POST /despesas` (`201 Created`, `Location: /despesas/{id}`, `DespesaResponse` sem `usuario`/`usuarioId`, `usuarioId` externo ignorado, `400 Bad Request` para campos em branco/nulos, `valor` `0`/negativo/3 decimais e JSON malformado) conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T003, T004, T005)

### Implementation for User Story 1

- [X] T008 [US1] Criar `DespesaService` (`@Service`, `@Transactional`) implementando `criar(DespesaRequest)` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/DespesaService.java` conforme as definições canônicas de `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.usuario`, `Despesa.descricao`, `Despesa.valor`, `Despesa.data`, `Despesa.categoria`, `DespesaRequest.descricao`, `DespesaRequest.valor`, `DespesaRequest.data`, `DespesaRequest.categoria`, `DespesaResponse.id`, `DespesaResponse.descricao`, `DespesaResponse.valor`, `DespesaResponse.data`, `DespesaResponse.categoria`) e `specs/012-crud-despesas-isolamento/research.md` (R1, R3) (depende de T004, T005, T006)
- [X] T009 [US1] Criar `DespesaExceptionHandler` (`@RestControllerAdvice(assignableTypes = DespesaController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/DespesaExceptionHandler.java` e criar `DespesaController` (`@RestController`, `@RequestMapping("/despesas")`, `@Tag`, `@SecurityRequirement`) expondo `POST /despesas` com anotações OpenAPI em `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/DespesaController.java` conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` e `specs/012-crud-despesas-isolamento/research.md` (R6) (depende de T003, T007, T008)

**Checkpoint**: User Story 1 (MVP) funcional e testada — `POST /despesas` cadastra despesas com precisão `BigDecimal`, DTO limpo e tratamento padronizado de erros.

---

## Phase 4: User Story 2 - Listagem e Filtragem de Despesas Próprias por Período e Categoria (Priority: P1)

**Goal**: Expor `GET /despesas` retornando exclusivamente as despesas da cabeleireira autenticada ordenadas por `data` decrescente (`id` decrescente em empate), com filtros opcionais inclusivos por `inicio`/`fim` (`LocalDate`) e `categoria` (case-insensitive após `trim()`), retorno `200 OK` com `[]` quando vazio e `400 Bad Request` para `inicio > fim` ou datas malformadas.

**Independent Test**: Executar `DespesaQueryContractTest` e as expansões de `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` validando todas as 8 combinações de filtro, ordenação decrescente, `categoria` em branco tratada como omitida, `inicio == fim`, `inicio > fim` (`400`), data malformada (`400`) e lista vazia (`200 []`).

### Tests for User Story 2

- [X] T010 [P] [US2] Criar `DespesaQueryContractTest` em `backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/DespesaQueryContractTest.java` validando via reflexão as 8 novas `@Query` JPQL em `DespesaRepository` (filtro `d.usuario.id = :usuarioId`, `ORDER BY d.data DESC, d.id DESC`, `LOWER(d.categoria) = LOWER(:categoria)` e limites inclusivos `d.data >= :inicio` / `d.data <= :fim`) e a preservação dos 4 métodos legados conforme `specs/012-crud-despesas-isolamento/data-model.md` (depende de T001)
- [X] T011 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/DespesaServiceTest.java` cobrindo o roteamento de `listar(inicio, fim, categoria)` para todos os 8 métodos do repositório, normalização de `categoria` em branco/`trim()`, `inicio == fim`, lançamento de `InvalidDespesaFilterException` quando `inicio > fim` e retorno de lista vazia (depende de T008)
- [X] T012 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java` cobrindo `GET /despesas` sem filtros (ordenação `data DESC, id DESC`), com apenas `inicio`, apenas `fim`, período completo, apenas `categoria` case-insensitive, filtros combinados, `categoria` em branco, lista vazia `[]`, `400 Bad Request` para `inicio > fim` e `400 Bad Request` para data malformada conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T009)

### Implementation for User Story 2

- [X] T013 [US2] Adicionar as 8 queries JPQL tipadas seguras para PostgreSQL (preservando os 4 métodos legados) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java` conforme as definições canônicas de `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.id`, `Despesa.usuario`, `Despesa.data`, `Despesa.categoria`, `Usuario.id`) e `specs/012-crud-despesas-isolamento/research.md` (R4) (depende de T010)
- [X] T014 [US2] Implementar `listar(LocalDate inicio, LocalDate fim, String categoria)` (`@Transactional(readOnly = true)`) com validação `inicio > fim` e normalização de `categoria` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/DespesaService.java` conforme `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.data`, `Despesa.categoria`, `DespesaResponse.id`, `DespesaResponse.descricao`, `DespesaResponse.valor`, `DespesaResponse.data`, `DespesaResponse.categoria`) e `specs/012-crud-despesas-isolamento/research.md` (R4) (depende de T003, T011, T013)
- [X] T015 [US2] Adicionar o endpoint `GET /despesas` com parâmetros opcionais `inicio`, `fim` e `categoria` e anotações OpenAPI em `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/DespesaController.java` conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T012, T014)

**Checkpoint**: User Stories 1 e 2 funcionais e testadas — criação e listagem filtrável/ordenada de despesas próprias prontas.

---

## Phase 5: User Story 3 - Consulta Detalhada e Atualização de Despesa Própria (Priority: P1)

**Goal**: Expor `GET /despesas/{id}` e `PUT /despesas/{id}` permitindo detalhar e atualizar uma despesa própria (preservando a propriedade original e aplicando todas as validações de entrada), retornando `404 Not Found` uniforme para IDs inexistentes ou de outra profissional e `400 Bad Request` para IDs ou payloads inválidos.

**Independent Test**: Executar as expansões de `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` validando `GET /despesas/{id}` (`200`, `400`, `404`) e `PUT /despesas/{id}` (`200` com `trim()` e escala `2`, preservação de `usuario`, `400` sem alterar dados anteriores e `404` anti-enumeração).

### Tests for User Story 3

- [X] T016 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/DespesaServiceTest.java` cobrindo `buscarPorId(Long)` e `atualizar(Long, DespesaRequest)` (sucesso com `trim()` e escala `2`, preservação da proprietária original e `DomainResourceNotFoundException` para ID inexistente ou de outra cabeleireira) (depende de T008)
- [X] T017 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java` cobrindo `GET /despesas/{id}` e `PUT /despesas/{id}` (`200 OK`, `400 Bad Request` para `id` não numérico e payload inválido preservando estado anterior, `404 Not Found` para ID inexistente) conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T009)

### Implementation for User Story 3

- [X] T018 [US3] Implementar `buscarPorId(Long)` e `atualizar(Long, DespesaRequest)` com helper `buscarDespesaDaUsuaria(Long)` usando `DomainOwnershipGuard.requireOwned(...)` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/DespesaService.java` conforme `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.id`, `Despesa.usuario`, `Despesa.descricao`, `Despesa.valor`, `Despesa.data`, `Despesa.categoria`, `DespesaRequest.descricao`, `DespesaRequest.valor`, `DespesaRequest.data`, `DespesaRequest.categoria`, `Usuario.id`) (depende de T016)
- [X] T019 [US3] Adicionar os endpoints `GET /despesas/{id}` e `PUT /despesas/{id}` com anotações OpenAPI em `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/DespesaController.java` conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T017, T018)

**Checkpoint**: User Stories 1, 2 e 3 funcionais e testadas — criação, listagem filtrada, detalhamento e atualização completos.

---

## Phase 6: User Story 4 - Exclusão Segura de Despesa Própria (Priority: P2)

**Goal**: Expor `DELETE /despesas/{id}` realizando exclusão física definitiva da despesa própria após dupla verificação de propriedade (`DomainOwnershipGuard` + `deleteByIdAndUsuarioId`), retornando `204 No Content` e garantindo que consultas subsequentes ao mesmo ID retornem `404 Not Found`.

**Independent Test**: Executar as expansões de `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` validando exclusão própria (`204 No Content`), desaparecimento da listagem, retorno `404 Not Found` em consultas/edições/exclusões subsequentes, `400 Bad Request` para ID não numérico e zero mutação quando a despesa não pertence à conta autenticada.

### Tests for User Story 4

- [X] T020 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/DespesaServiceTest.java` cobrindo `excluir(Long)` (invocação de `deleteByIdAndUsuarioId(id, usuarioId)` após `requireOwned` e `DomainResourceNotFoundException` sem chamar delete para ID inexistente ou de outra cabeleireira) (depende de T018)
- [X] T021 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java` cobrindo `DELETE /despesas/{id}` (`204 No Content`, remoção definitiva da listagem, `404 Not Found` em `GET`/`PUT`/`DELETE` subsequentes e `400 Bad Request` para `id` não numérico) conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T019)

### Implementation for User Story 4

- [X] T022 [US4] Implementar `excluir(Long)` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/DespesaService.java` reutilizando `buscarDespesaDaUsuaria(id)` seguido de `despesaRepository.deleteByIdAndUsuarioId(despesa.getId(), usuarioId)` conforme `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.id`, `Despesa.usuario`, `Usuario.id`) e `specs/012-crud-despesas-isolamento/research.md` (R5) (depende de T020)
- [X] T023 [US4] Adicionar o endpoint `DELETE /despesas/{id}` retornando `204 No Content` com anotações OpenAPI em `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/DespesaController.java` conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T021, T022)

**Checkpoint**: CRUD completo (`POST`, `GET`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`) funcional e testado.

---

## Phase 7: User Story 5 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras (Priority: P1)

**Goal**: Comprovar de forma integrada, sobre todos os 5 endpoints juntos, o bloqueio imediato de requisições sem JWT válido (`401 Unauthorized` stateless, sem acessar `DespesaRepository`) e o isolamento estrito entre Cabeleireira A e Cabeleireira B (`404 Not Found` anti-enumeração, sem vazamento nem alteração de dados de terceiros).

**Independent Test**: Executar as expansões de `DespesaControllerSecurityAndIsolationTest` (com `SecurityConfig` e `JwtService` reais) e `DespesaQueryContractTest` cobrindo todos os 5 endpoints com tokens ausente, malformado, assinatura inválida e expirado, além de matriz completa de isolamento A↔B.

### Tests for User Story 5

- [X] T024 [P] [US5] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java` cobrindo `401 Unauthorized` (`ApiErrorResponse`, sessão HTTP ausente, `verifyNoInteractions(despesaRepository)`) nos 5 endpoints para JWT ausente, malformado, assinatura inválida e expirado, e isolamento estrito A↔B em listagem/filtros (zero vazamento) e `GET`/`PUT`/`DELETE /despesas/{idB}` (`404 Not Found` uniforme preservando dados de B) conforme `specs/012-crud-despesas-isolamento/contracts/despesas-api.yaml` (depende de T023)
- [X] T025 [P] [US5] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/DespesaQueryContractTest.java` auditando que 100% dos métodos `@Query` declarados em `DespesaRepository` filtram obrigatoriamente por `d.usuario.id = :usuarioId` conforme `specs/012-crud-despesas-isolamento/data-model.md` (`Despesa.usuario`, `Usuario.id`) (depende de T013)

**Checkpoint**: Segurança stateless (`401`), política anti-enumeração (`404`) e isolamento multi-tenant comprovados em todas as camadas e endpoints.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Atualização da collection e environment Postman versionados, execução das suítes Maven (módulo `financeiro` + regressão completa), validação de fronteiras modulares e auditoria final conforme `quickstart.md`.

- [X] T026 [P] Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` ajustando metadados (27 endpoints, Semanas 2, 3 e 4), adicionando variáveis de coleção `despesaId` e `despesaIdB` (vazias) e criando a pasta `10 - Despesas (Financeiro)` com os 15 requests sequenciais (criar principal, criar secundária, criar da Cabeleireira B, listar todas, filtrar por período, filtrar por categoria case-insensitive, filtros combinados, período invertido `400`, detalhar `200`, atualizar `200`, payload inválido `400`, ID inexistente `404`, isolamento cross-tenant `404` com `{{tokenB}}`, excluir `204`, confirmar exclusão `404`) usando apenas `{{baseUrl}}`, `{{token}}`, `{{tokenB}}`, `{{despesaId}}` e `{{despesaIdB}}` sem credenciais hardcoded conforme `specs/012-crud-despesas-isolamento/research.md` (R8) e `specs/012-crud-despesas-isolamento/quickstart.md` (depende de T023)
- [X] T027 [P] Atualizar `backend/docs/postman/software-da-juju-local.postman_environment.json` adicionando as variáveis `despesaId` e `despesaIdB` com valores iniciais vazios e sem credenciais hardcoded conforme `specs/012-crud-despesas-isolamento/research.md` (R8)
- [X] T028 Executar `.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"` e `.\mvnw.cmd test` em `backend/` confirmando sucesso das 3 novas suítes espelhadas e regressão limpa (`DomainEntitiesMappingTest` e `MultiTenantDomainIsolationTest`), validar sintaxe JSON e ausência de credenciais hardcoded nos dois arquivos de `backend/docs/postman/`, confirmar `git diff --stat` restrito a `financeiro/` e `backend/docs/postman/` (zero mudanças em `Despesa.java`, migrations e outros módulos) e conferir todos os cenários de `specs/012-crud-despesas-isolamento/quickstart.md` (depende de T024, T025, T026, T027)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — iniciar imediatamente (`T001` ∥ `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` ∥ `T004` ∥ `T005`).
- **User Story 1 (Phase 3 — P1 🎯 MVP)**: Depende de Phase 2 (`T006` ∥ `T007` → `T008` → `T009`).
- **User Story 2 (Phase 4 — P1)**: Depende de US1 (`T010` ∥ `T011` ∥ `T012` → `T013` → `T014` → `T015`).
- **User Story 3 (Phase 5 — P1)**: Depende de US1 (`T016` ∥ `T017` → `T018` → `T019`; sequenciar `DespesaService.java` e `DespesaController.java` após US2 para evitar conflito de arquivo).
- **User Story 4 (Phase 6 — P2)**: Depende de US3 (`T020` ∥ `T021` → `T022` → `T023`).
- **User Story 5 (Phase 7 — P1)**: Depende de US2 e US4 (`T024` ∥ `T025`; valida segurança e isolamento sobre os 5 endpoints juntos).
- **Polish (Phase 8)**: `T026` ∥ `T027` dependem de `T023` (podem rodar em paralelo com US5); `T028` depende de `T024`, `T025`, `T026` e `T027`.

### User Story Dependencies

- **User Story 1 (P1 🎯 MVP)**: Independente após Phase 2 (`POST /despesas` funcional e testável isoladamente).
- **User Story 2 (P1)**: Independentemente testável; adiciona as 8 queries JPQL e `GET /despesas` com filtros e ordenação.
- **User Story 3 (P1)**: Independentemente testável; adiciona `GET /despesas/{id}` e `PUT /despesas/{id}` com verificação de propriedade.
- **User Story 4 (P2)**: Independentemente testável; adiciona `DELETE /despesas/{id}` (exclusão física com dupla checagem de propriedade).
- **User Story 5 (P1)**: Consolida e verifica segurança JWT (`401`) e isolamento multi-tenant (`404`) sobre todos os 5 endpoints e todas as queries do repositório.

### Parallel Opportunities

- **Setup**: `T001` ∥ `T002`
- **Foundational**: `T003` ∥ `T004` ∥ `T005`
- **US1 (Tests)**: `T006` ∥ `T007`
- **US2 (Tests)**: `T010` ∥ `T011` ∥ `T012`
- **US3 (Tests)**: `T016` ∥ `T017`
- **US4 (Tests)**: `T020` ∥ `T021`
- **US5 + Postman**: `T024` ∥ `T025` ∥ `T026` ∥ `T027`

---

## Parallel Example: Foundational, US1 & US5/Postman

```text
# Phase 2 — Foundational em paralelo (arquivos distintos):
T003 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/InvalidDespesaFilterException.java
T004 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/DespesaRequest.java
T005 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/DespesaResponse.java

# Phase 3 — Testes de US1 em paralelo (arquivos distintos):
T006 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/service/DespesaServiceTest.java
T007 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java

# Phases 7 & 8 — Auditoria US5 e atualização Postman em paralelo (arquivos distintos):
T024 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/DespesaControllerSecurityAndIsolationTest.java
T025 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/DespesaQueryContractTest.java
T026 -> backend/docs/postman/software-da-juju.postman_collection.json
T027 -> backend/docs/postman/software-da-juju-local.postman_environment.json
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir Phase 1 (Setup: `T001`–`T002`) e Phase 2 (Foundational: `T003`–`T005`).
2. Concluir Phase 3 (User Story 1: `T006`–`T009` — `POST /despesas`).
3. Validar independentemente `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` para o fluxo de criação.

### Incremental Delivery

1. Setup + Foundational → exceção `InvalidDespesaFilterException` e DTOs `DespesaRequest`/`DespesaResponse` prontos.
2. US1 → `POST /despesas` funcional com precisão `BigDecimal` e isolamento automático (MVP).
3. US2 → 8 queries JPQL seguras para PostgreSQL + `GET /despesas` com filtros inclusivos de período/categoria e ordenação decrescente.
4. US3 → `GET /despesas/{id}` e `PUT /despesas/{id}` com preservação de propriedade e política anti-enumeração.
5. US4 → `DELETE /despesas/{id}` com exclusão física segura e dupla checagem de propriedade.
6. US5 → verificação integrada de autenticação stateless (`401`) e isolamento A↔B (`404`) em todos os endpoints e queries.
7. Polish (`T026`–`T028`) → collection/environment Postman atualizados (`10 - Despesas (Financeiro)`), suíte Maven completa e auditoria final do diff.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependências pendentes.
- Nenhuma nova migration Flyway nem nova dependência em `backend/pom.xml` é necessária.
- `Despesa.java` permanece inalterada para preservar `DomainEntitiesMappingTest` (`despesaSemCategoria`); a obrigatoriedade de `categoria` é aplicada exclusivamente em `DespesaRequest`.
- Todos os artefatos de código Java e testes permanecem encapsulados no módulo `financeiro` (`src/main` e `src/test`), mantendo `auth`, `cliente`, `catalogo` e `agenda` inalterados.
- Os arquivos Postman em `backend/docs/postman/` utilizam apenas variáveis de ambiente (`{{baseUrl}}`, `{{token}}`, `{{tokenB}}`, `{{despesaId}}`, `{{despesaIdB}}`), sem credenciais hardcoded.
- **Resultado da execução Maven (2026-12-24)**: `.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"` → **18/18** passaram (`DespesaQueryContractTest` 3/3, `DespesaServiceTest` 8/8, `DespesaControllerSecurityAndIsolationTest` 7/7); `.\mvnw.cmd test -Dtest="!JujubasApplicationTests"` → **199/199** passaram com 0 falhas e 0 erros (incluindo `DomainEntitiesMappingTest` 11/11 e `MultiTenantDomainIsolationTest`). `JujubasApplicationTests` foi excluído por exigir credencial externa do PostgreSQL local.
