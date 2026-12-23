---
description: "Lista de tarefas executÃ¡veis para implementaÃ§Ã£o do card [S3-03] â€” TransiÃ§Ãµes de Status do Atendimento (AGENDADO -> CONCLUIDO / CANCELADO) com isolamento de domÃ­nio por cabeleireira"
---

# Tasks: TransiÃ§Ãµes de Status do Atendimento

**Input**: Design documents from `/specs/008-transicoes-status-atendimento/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/atendimentos-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do mÃ³dulo `agenda` (`entity`, `service`, `controller`) sÃ£o obrigatÃ³rios nesta entrega (`spec.md` FR-012, FR-013 e Definition of Done) e precedem a implementaÃ§Ã£o nas histÃ³rias de usuÃ¡rio.

**Organization**: As tarefas estÃ£o agrupadas por histÃ³ria de usuÃ¡rio (`US1` a `US4`, todas `Priority: P1`, na ordem definida em `spec.md`) para permitir implementaÃ§Ã£o, teste e validaÃ§Ã£o incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependÃªncia de tarefas incompletas)
- **[Story]**: HistÃ³ria de usuÃ¡rio correspondente (`US1`, `US2`, `US3`, `US4`)
- Caminhos exatos de arquivo incluÃ­dos em todas as tarefas

## Path Conventions

- **CÃ³digo-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: ConferÃªncia das classes existentes nos mÃ³dulos `agenda` e `auth` e auditoria das fronteiras modulares e do schema Flyway antes da implementaÃ§Ã£o das transiÃ§Ãµes de status.

- [X] T001 Verificar a aderÃªncia das classes existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/StatusAtendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/DomainOwnershipGuard.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java` Ã s definiÃ§Ãµes canÃ´nicas de `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.valorTotal`, `Atendimento.anotacoesTecnicas`, `Atendimento.itens`, `AtendimentoResponse.id`, `AtendimentoResponse.dataHora`, `AtendimentoResponse.status`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.anotacoesTecnicas`, `AtendimentoResponse.cliente`, `AtendimentoResponse.itens`)
- [X] T002 [P] Auditar a preservaÃ§Ã£o das fronteiras do MonÃ³lito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`, bem como as suÃ­tes `[S3-01]` e `[S3-02]` existentes em `backend/src/test/java/com/br/lfp/jujubas/agenda/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Primitivas compartilhadas de exceÃ§Ã£o de domÃ­nio, regra base da mÃ¡quina de estados no enum e tratamento global `409 Conflict` no mÃ³dulo `agenda`.

**âš ï¸ CRITICAL**: Nenhuma histÃ³ria de usuÃ¡rio pode iniciar implementaÃ§Ã£o antes da conclusÃ£o desta fase.

- [X] T003 [P] Criar a exceÃ§Ã£o de domÃ­nio `InvalidAtendimentoStatusTransitionException` em `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/InvalidAtendimentoStatusTransitionException.java` estendendo `RuntimeException` com construtor `(StatusAtendimento statusAtual, StatusAtendimento statusDestino)` e mensagem padronizada em portuguÃªs conforme `specs/008-transicoes-status-atendimento/data-model.md` e `specs/008-transicoes-status-atendimento/research.md` (R3)
- [X] T004 [P] Adicionar o mÃ©todo `podeTransitarPara(StatusAtendimento destino)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/StatusAtendimento.java` permitindo exclusivamente `AGENDADO -> CONCLUIDO` e `AGENDADO -> CANCELADO` conforme a definiÃ§Ã£o canÃ´nica de `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.status`) e `specs/008-transicoes-status-atendimento/research.md` (R2)
- [X] T005 Registrar `@ExceptionHandler(InvalidAtendimentoStatusTransitionException.class)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java` retornando HTTP `409 Conflict` com `ApiErrorResponse.of(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI())` conforme `specs/008-transicoes-status-atendimento/data-model.md` e `specs/008-transicoes-status-atendimento/research.md` (R3) (depende de T003)

**Checkpoint**: FundaÃ§Ã£o da mÃ¡quina de estados e tratamento `409 Conflict` prontos â€” as histÃ³rias de usuÃ¡rio podem iniciar.

---

## Phase 3: User Story 1 - ConclusÃ£o de Atendimento Agendado com Registro Opcional de AnotaÃ§Ãµes TÃ©cnicas (Priority: P1) ðŸŽ¯ MVP

**Goal**: Permitir que a cabeleireira autenticada conclua um atendimento prÃ³prio `AGENDADO` via `PATCH /atendimentos/{id}/concluir`, aceitando opcionalmente `anotacoesTecnicas` (normalizadas para `null` quando omitidas, nulas ou apenas espaÃ§os), preservando integralmente `dataHora`, `cliente`, `itens`, `precoPraticado` e `valorTotal`, mesmo apÃ³s inativaÃ§Ã£o lÃ³gica ou reajuste de preÃ§o no catÃ¡logo.

**Independent Test**: Executar `AtendimentoStatusTransitionDomainTest`, `AtendimentoStatusTransitionServiceTest` e `AtendimentoStatusTransitionContractTest` concluindo atendimentos `AGENDADO` sem corpo, com `{}` e com `anotacoesTecnicas` preenchidas/em branco, confirmando transiÃ§Ã£o para `CONCLUIDO`, normalizaÃ§Ã£o de texto, `@Transactional` read-write e preservaÃ§Ã£o integral de itens e valores.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementaÃ§Ã£o da conclusÃ£o**

- [X] T006 [P] [US1] Criar `AtendimentoStatusTransitionDomainTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoStatusTransitionDomainTest.java` cobrindo `Atendimento.concluir(String)` para texto preenchido com `trim()`, string vazia/apenas espaÃ§os/nula normalizada para `null`, transiÃ§Ã£o `AGENDADO -> CONCLUIDO` e preservaÃ§Ã£o integral de `dataHora`, `cliente`, `itens`, `precoPraticado` e `valorTotal` (depende de T004)
- [X] T007 [P] [US1] Criar `AtendimentoStatusTransitionServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoStatusTransitionServiceTest.java` cobrindo `AtendimentoService.concluir` com request nulo, vazio e preenchido, preservaÃ§Ã£o de itens/valores mesmo com cliente ou serviÃ§o inativados ou reajustados apÃ³s o agendamento, invocaÃ§Ã£o de `findWithDetalhesByIdAndUsuarioId` e `save` uma Ãºnica vez, e verificaÃ§Ã£o por reflexÃ£o de `@Transactional(readOnly = false)` (depende de T003, T004)
- [X] T008 [P] [US1] Criar `AtendimentoStatusTransitionContractTest` (`@WebMvcTest` para `AtendimentoController`) em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoStatusTransitionContractTest.java` cobrindo `PATCH /atendimentos/{id}/concluir` sem corpo, com `{}`, com `anotacoesTecnicas` preenchidas/em branco (`200 OK` com `AtendimentoResponse` completo) e rejeiÃ§Ã£o `400 Bad Request` para JSON malformado ou `{id}` invÃ¡lido conforme `specs/008-transicoes-status-atendimento/contracts/atendimentos-api.yaml` (depende de T005)

### Implementation for User Story 1

- [X] T009 [P] [US1] Criar o record `ConcluirAtendimentoRequest` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ConcluirAtendimentoRequest.java` conforme a definiÃ§Ã£o canÃ´nica de `specs/008-transicoes-status-atendimento/data-model.md` (`ConcluirAtendimentoRequest.anotacoesTecnicas`) e `specs/008-transicoes-status-atendimento/research.md` (R5) (depende de T006, T007, T008)
- [X] T010 [P] [US1] Implementar `concluir(String anotacoesTecnicas)` e o helper privado `validarTransicaoPara(StatusAtendimento destino)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java` aplicando normalizaÃ§Ã£o de texto e preservando todos os demais campos conforme `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.status`, `Atendimento.anotacoesTecnicas`, `Atendimento.valorTotal`, `Atendimento.itens`, `Atendimento.dataHora`, `Atendimento.cliente`) e `specs/008-transicoes-status-atendimento/research.md` (R2, R5) (depende de T006, T007, T008)
- [X] T011 [US1] Implementar `@Transactional public AtendimentoResponse concluir(Long id, ConcluirAtendimentoRequest request)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` resolvendo a usuÃ¡ria via `AuthenticatedUserProvider`, buscando com `findWithDetalhesByIdAndUsuarioId` + `DomainOwnershipGuard.requireOwned` antes de chamar `atendimento.concluir(...)`, persistindo com `save` e retornando `AtendimentoResponse.from(salvo)` conforme `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.usuario`, `Atendimento.status`, `Atendimento.anotacoesTecnicas`, `ConcluirAtendimentoRequest.anotacoesTecnicas`, `AtendimentoResponse.id`, `AtendimentoResponse.dataHora`, `AtendimentoResponse.status`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.anotacoesTecnicas`, `AtendimentoResponse.cliente`, `AtendimentoResponse.itens`) e `specs/008-transicoes-status-atendimento/research.md` (R4, R6) (depende de T009, T010)
- [X] T012 [US1] Adicionar o endpoint `@PatchMapping("/{id}/concluir")` com `@RequestBody(required = false) @Valid ConcluirAtendimentoRequest request` e anotaÃ§Ãµes OpenAPI (`@Operation`, `@ApiResponses` para `200`, `400`, `401`, `404`, `409`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` conforme `specs/008-transicoes-status-atendimento/contracts/atendimentos-api.yaml` (depende de T011)

**Checkpoint**: User Story 1 (MVP) funcional e verificada â€” conclusÃ£o de atendimento com `anotacoesTecnicas` opcionais e preservaÃ§Ã£o de histÃ³rico.

---

## Phase 4: User Story 2 - Cancelamento de Atendimento Agendado (Priority: P1)

**Goal**: Permitir que a cabeleireira autenticada cancele um atendimento prÃ³prio `AGENDADO` via `PATCH /atendimentos/{id}/cancelar`, transitando para `CANCELADO` sem corpo de requisiÃ§Ã£o e preservando integralmente todos os dados originais, itens, preÃ§os praticados e valor total.

**Independent Test**: Executar os testes de cancelamento nas 3 suÃ­tes (`entity`, `service`, `controller`) validando `AGENDADO -> CANCELADO` (`200 OK`), preservaÃ§Ã£o integral de dados/valores (inclusive com cliente ou serviÃ§o inativados) e anotaÃ§Ã£o `@Transactional(readOnly = false)`.

### Tests for User Story 2

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementaÃ§Ã£o do cancelamento**

- [X] T013 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoStatusTransitionDomainTest.java`, `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoStatusTransitionServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoStatusTransitionContractTest.java` cobrindo `Atendimento.cancelar()`, `AtendimentoService.cancelar(Long)` (`@Transactional(readOnly = false)`, cliente/serviÃ§o inativos, Ãºnica chamada a `save`) e `PATCH /atendimentos/{id}/cancelar` (`200 OK` com `status = CANCELADO` e preservaÃ§Ã£o de `anotacoesTecnicas`, `itens`, `precoPraticado` e `valorTotal`) conforme `specs/008-transicoes-status-atendimento/contracts/atendimentos-api.yaml` (depende de T012)

### Implementation for User Story 2

- [X] T014 [US2] Implementar `cancelar()` em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java` reutilizando `validarTransicaoPara(StatusAtendimento.CANCELADO)` e preservando todos os demais campos conforme `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.status`, `Atendimento.anotacoesTecnicas`, `Atendimento.valorTotal`, `Atendimento.itens`, `Atendimento.dataHora`, `Atendimento.cliente`) e `specs/008-transicoes-status-atendimento/research.md` (R2) (depende de T013)
- [X] T015 [US2] Implementar `@Transactional public AtendimentoResponse cancelar(Long id)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` aplicando verificaÃ§Ã£o de posse via `findWithDetalhesByIdAndUsuarioId` + `DomainOwnershipGuard.requireOwned` antes de `atendimento.cancelar()`, persistindo com `save` e retornando `AtendimentoResponse.from(salvo)` conforme `specs/008-transicoes-status-atendimento/data-model.md` (`Atendimento.usuario`, `Atendimento.status`, `AtendimentoResponse.status`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.itens`) e `specs/008-transicoes-status-atendimento/research.md` (R4, R6) (depende de T014)
- [X] T016 [US2] Adicionar o endpoint `@PatchMapping("/{id}/cancelar")` com anotaÃ§Ãµes OpenAPI (`@Operation`, `@ApiResponses` para `200`, `400`, `401`, `404`, `409`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` conforme `specs/008-transicoes-status-atendimento/contracts/atendimentos-api.yaml` (depende de T015)

**Checkpoint**: User Stories 1 e 2 funcionais â€” conclusÃ£o e cancelamento de atendimentos `AGENDADO` disponÃ­veis e testados.

---

## Phase 5: User Story 3 - Bloqueio Estrito de TransiÃ§Ãµes InvÃ¡lidas da MÃ¡quina de Estados (Priority: P1)

**Goal**: Comprovar e blindar o bloqueio estrito de todas as transiÃ§Ãµes invÃ¡lidas a partir de `CONCLUIDO` e `CANCELADO` (repetiÃ§Ãµes, cruzamentos entre estados finais e tentativas de reversÃ£o para `AGENDADO`), retornando `409 Conflict` padronizado (`ApiErrorResponse`) sem modificar nenhum campo nem gravar alteraÃ§Ãµes.

**Independent Test**: Executar os cenÃ¡rios negativos da matriz 3Ã—3 nas suÃ­tes `entity`, `service` e `controller`, comprovando exceÃ§Ã£o `InvalidAtendimentoStatusTransitionException`, `save` nunca chamado, preservaÃ§Ã£o de `anotacoesTecnicas` prÃ©-existentes e HTTP `409 Conflict` padronizado.

### Tests for User Story 3

- [X] T017 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoStatusTransitionDomainTest.java` cobrindo a matriz 3Ã—3 completa (+ `null`) de `StatusAtendimento.podeTransitarPara` e todas as transiÃ§Ãµes invÃ¡lidas (`CONCLUIDO -> CANCELADO`, `CONCLUIDO -> CONCLUIDO` inclusive com novas anotaÃ§Ãµes, `CANCELADO -> CONCLUIDO`, `CANCELADO -> CANCELADO`) validando lanÃ§amento de `InvalidAtendimentoStatusTransitionException` sem mutaÃ§Ã£o de estado, anotaÃ§Ãµes ou valores (depende de T014)
- [X] T018 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoStatusTransitionServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoStatusTransitionContractTest.java` cobrindo `save` nunca chamado em todas as transiÃ§Ãµes invÃ¡lidas (inclusive tentativa de reconcluir com novas `anotacoesTecnicas`) e resposta HTTP `409 Conflict` com `ApiErrorResponse` padronizada conforme `specs/008-transicoes-status-atendimento/contracts/atendimentos-api.yaml` (depende de T016)

**Checkpoint**: MÃ¡quina de estados 100% blindada contra transiÃ§Ãµes invÃ¡lidas e repetiÃ§Ãµes em estados finais.

---

## Phase 6: User Story 4 - Isolamento Estrito de DomÃ­nio e SeguranÃ§a nas TransiÃ§Ãµes de SituaÃ§Ã£o (Priority: P1)

**Goal**: Comprovar que ambas as rotas de transiÃ§Ã£o exigem JWT vÃ¡lido (`401 Unauthorized`) e executam verificaÃ§Ã£o de posse antes da mÃ¡quina de estados, retornando `404 Not Found` uniforme (anti-enumeraÃ§Ã£o) para atendimentos inexistentes ou pertencentes a outra cabeleireira (inclusive quando jÃ¡ `CONCLUIDO` ou `CANCELADO`).

**Independent Test**: Executar os cenÃ¡rios de seguranÃ§a e isolamento nas suÃ­tes `service` e `controller` com `TestJwtSupport`, validando bloqueio `401` sem JWT/token invÃ¡lido/expirado e `404` uniforme (nunca `409`) em acesso cruzado para atendimentos em qualquer status.

### Tests for User Story 4

- [X] T019 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoStatusTransitionServiceTest.java` cobrindo atendimento inexistente e acesso cruzado contra atendimentos de outra cabeleireira (em `AGENDADO`, `CONCLUIDO` e `CANCELADO`), comprovando que `DomainResourceNotFoundException` Ã© lanÃ§ada **antes** da mÃ¡quina de estados e que `save` nunca Ã© invocado (depende de T015)
- [X] T020 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoStatusTransitionContractTest.java` cobrindo `401 Unauthorized` (token ausente, invÃ¡lido e expirado via `TestJwtSupport`) e `404 Not Found` uniforme com mesma mensagem anti-enumeraÃ§Ã£o para ID inexistente e acesso cruzado em `PATCH /atendimentos/{id}/concluir` e `PATCH /atendimentos/{id}/cancelar`, alÃ©m de `400 Bad Request` para `{id}` nÃ£o numÃ©rico em `/cancelar` (depende de T016)

**Checkpoint**: SeguranÃ§a stateless e isolamento estrito entre cabeleireiras comprovados em todas as rotas de transiÃ§Ã£o.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: ExecuÃ§Ã£o completa da suÃ­te Maven, conferÃªncia do guia `quickstart.md` e auditoria final do escopo modular.

- [X] T021 Executar `.\mvnw.cmd test` em `backend/` garantindo 100% de sucesso (incluindo as novas suÃ­tes `entity`, `service` e `controller` e regressÃ£o de `[S3-01]` e `[S3-02]`), revisar aderÃªncia aos cenÃ¡rios de `specs/008-transicoes-status-atendimento/quickstart.md` e auditar `git diff --stat` confirmando alteraÃ§Ãµes restritas a `backend/src/{main,test}/java/com/br/lfp/jujubas/agenda/` (depende de T017, T018, T019, T020)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependÃªncias â€” iniciar imediatamente (`T001`, `T002` em paralelo).
- **Foundational (Phase 2)**: Depende de Phase 1 â€” **BLOQUEIA** todas as histÃ³rias de usuÃ¡rio (`T003` e `T004` em paralelo; `T005` depende de `T003`).
- **User Story 1 (Phase 3 â€” P1 ðŸŽ¯ MVP)**: Depende de Phase 2 (`T006`, `T007`, `T008` em paralelo â†’ `T009`, `T010` em paralelo â†’ `T011` â†’ `T012`).
- **User Story 2 (Phase 4 â€” P1)**: Depende da conclusÃ£o dos arquivos compartilhados de US1 (`T013` â†’ `T014` â†’ `T015` â†’ `T016`).
- **User Story 3 (Phase 5 â€” P1)**: Depende de US1 e US2 (`T017` e `T018` em paralelo).
- **User Story 4 (Phase 6 â€” P1)**: Depende de US1 e US2 (`T019` e `T020` em paralelo; podem rodar em paralelo com US3).
- **Polish (Phase 7)**: Depende de `T017`, `T018`, `T019` e `T020` (`T021`).

### Parallel Opportunities

- **Setup**: `T001` âˆ¥ `T002`
- **Foundational**: `T003` âˆ¥ `T004`
- **US1 (Tests)**: `T006` âˆ¥ `T007` âˆ¥ `T008`
- **US1 (Implementation)**: `T009` âˆ¥ `T010`
- **US3 & US4 (Tests)**: `T017` âˆ¥ `T018` âˆ¥ `T019` âˆ¥ `T020`

---

## Parallel Example: User Story 1

```text
# Escrever os testes de US1 em paralelo (arquivos distintos):
T006 -> backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoStatusTransitionDomainTest.java
T007 -> backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoStatusTransitionServiceTest.java
T008 -> backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoStatusTransitionContractTest.java

# Implementar DTO e mÃ©todo de domÃ­nio de US1 em paralelo (arquivos distintos):
T009 -> backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ConcluirAtendimentoRequest.java
T010 -> backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Concluir Phase 1 (Setup) e Phase 2 (Foundational).
2. Concluir Phase 3 (User Story 1 â€” `PATCH /atendimentos/{id}/concluir` com `anotacoesTecnicas` opcionais e preservaÃ§Ã£o de histÃ³rico).
3. Validar independentemente as 3 suÃ­tes de US1.

### Incremental Delivery

1. Setup + Foundational â†’ exceÃ§Ã£o `409 Conflict` e regra base da mÃ¡quina de estados prontas.
2. US1 â†’ conclusÃ£o de atendimento `AGENDADO -> CONCLUIDO` entregue e testada (MVP).
3. US2 â†’ cancelamento de atendimento `AGENDADO -> CANCELADO` entregue e testado.
4. US3 â†’ matriz completa de transiÃ§Ãµes invÃ¡lidas comprovada em domÃ­nio, serviÃ§o e contrato HTTP (`409`).
5. US4 â†’ seguranÃ§a stateless (`401`) e isolamento anti-enumeraÃ§Ã£o (`404` antes da mÃ¡quina de estados) comprovados.
6. Polish (`T021`) â†’ regressÃ£o completa via `.\mvnw.cmd test` e auditoria final do escopo modular.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependÃªncias pendentes.
- Nenhuma nova migration Flyway nem nova dependÃªncia em `backend/pom.xml` Ã© necessÃ¡ria.
- Todas as alteraÃ§Ãµes permanecem estritamente encapsuladas no mÃ³dulo `agenda` (`src/main` e `src/test`).
