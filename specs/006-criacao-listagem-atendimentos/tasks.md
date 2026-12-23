---
description: "Lista de tarefas executáveis para implementação do card [S3-01] — Criação e Listagem de Atendimentos (Agenda) com isolamento de domínio por cabeleireira"
---

# Tasks: Criação e Listagem de Atendimentos na Agenda com Isolamento de Domínio

**Input**: Design documents from `/specs/006-criacao-listagem-atendimentos/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/atendimentos-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados de serviço unitário, controller com segurança JWT real e isolamento multi-cabeleireira, e validação de contratos/erros HTTP são obrigatórios neste card (`spec.md` SC-003, SC-004 e Definition of Done) e acompanham cada história de usuário.

**Organization**: As tarefas estão organizadas por história de usuário em ordem de prioridade para permitir implementação e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US4`, `US3`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência das entidades existentes e das fronteiras modulares/schema antes da implementação do módulo `agenda`.

- [X] T001 Verificar a estrutura do módulo `agenda` e a aderência das entidades existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/ItemAtendimento.java` e `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/StatusAtendimento.java` às definições canônicas de `specs/006-criacao-listagem-atendimentos/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.valorTotal`, `Atendimento.anotacoesTecnicas`, `Atendimento.itens`, `ItemAtendimento.id`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `ItemAtendimento.precoPraticado`, `StatusAtendimento.AGENDADO`, `StatusAtendimento.CONCLUIDO`, `StatusAtendimento.CANCELADO`)
- [X] T002 [P] Auditar a preservação das fronteiras modulares e do schema existente mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Evolução de `AtendimentoRepository` com queries escopadas e `JOIN FETCH`, criação dos DTOs `record` de entrada e saída e criação da exceção específica de filtros de agenda que bloqueiam todas as histórias de usuário.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Estender `AtendimentoRepository` em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` preservando os quatro métodos de `[S2-01]` e `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/ItemAtendimentoRepository.java`, adicionando `findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc`, `findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc` e `findWithDetalhesByIdAndUsuarioId` com `JOIN FETCH` e intervalo semiaberto conforme `specs/006-criacao-listagem-atendimentos/data-model.md` e `specs/006-criacao-listagem-atendimentos/research.md`
- [X] T004 [P] Criar o record `ItemAtendimentoRequest` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoRequest.java` implementando a definição canônica de `specs/006-criacao-listagem-atendimentos/data-model.md` (`ItemAtendimentoRequest.servicoId`)
- [X] T005 Criar o record `AtendimentoRequest` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoRequest.java` implementando as definições canônicas de `specs/006-criacao-listagem-atendimentos/data-model.md` (`AtendimentoRequest.clienteId`, `AtendimentoRequest.dataHora`, `AtendimentoRequest.servicos`) (depende de T004)
- [X] T006 [P] Criar o record `ClienteResumoResponse` com fábrica `from(Cliente)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ClienteResumoResponse.java` projetando os campos definidos em `specs/006-criacao-listagem-atendimentos/data-model.md` (`ClienteResumoResponse.id`, `ClienteResumoResponse.nome`, `ClienteResumoResponse.telefone`)
- [X] T007 [P] Criar o record `ItemAtendimentoResponse` com fábrica `from(ItemAtendimento)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoResponse.java` projetando os campos definidos em `specs/006-criacao-listagem-atendimentos/data-model.md` (`ItemAtendimentoResponse.id`, `ItemAtendimentoResponse.servicoId`, `ItemAtendimentoResponse.categoria`, `ItemAtendimentoResponse.nomeVariacao`, `ItemAtendimentoResponse.precoPraticado`)
- [X] T008 Criar o record `AtendimentoResponse` com fábrica `from(Atendimento)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoResponse.java` projetando os campos definidos em `specs/006-criacao-listagem-atendimentos/data-model.md` (`AtendimentoResponse.id`, `AtendimentoResponse.dataHora`, `AtendimentoResponse.status`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.anotacoesTecnicas`, `AtendimentoResponse.cliente`, `AtendimentoResponse.itens`) e omitindo dados da proprietária e entidades JPA (depende de T006, T007)
- [X] T009 [P] Criar `InvalidAgendaFilterException` em `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/InvalidAgendaFilterException.java` para sinalizar filtros inconsistentes ou conflitantes de agenda conforme `specs/006-criacao-listagem-atendimentos/data-model.md`

**Checkpoint**: Fundação pronta — a implementação das histórias de usuário pode começar.

---

## Phase 3: User Story 1 - Agendamento de Novo Atendimento com Cliente e Serviços Próprios (Priority: P1) 🎯 MVP

**Goal**: Permitir que a cabeleireira autenticada agende um novo atendimento (`POST /atendimentos`) vinculando cliente ativa própria, data/hora e lista não vazia de serviços ativos do próprio catálogo, sempre persistindo atomicamente com `status = AGENDADO`, `precoPraticado` inicial copiado do catálogo e `valorTotal` igual à soma dos itens, retornando HTTP `201 Created` com `Location` e `AtendimentoResponse`.

**Independent Test**: Executar `POST /atendimentos` com token JWT válido enviando 1 serviço, múltiplos serviços, serviço repetido, `usuarioId` e `status` arbitrários injetados no JSON, payloads inválidos (`400`) e referências inexistentes, inativas ou de outra profissional (`404` sem gravação parcial), confirmando `201 Created` vinculado à profissional autenticada via `AtendimentoServiceTest`, `AtendimentoControllerSecurityAndIsolationTest` e `AtendimentoContractAndErrorHandlingTest`.

### Implementation for User Story 1

- [X] T010 [US1] Criar `AtendimentoService` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` implementando `criar(AtendimentoRequest)` (`@Transactional`) com resolução exclusiva da proprietária via `AuthenticatedUserProvider`, validação de posse e atividade de cliente e serviços via `DomainOwnershipGuard.requireOwned` (`ClienteRepository.findByIdAndUsuarioIdAndAtivoTrue` e `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue` com cache por requisição) e persistência atômica conforme `specs/006-criacao-listagem-atendimentos/data-model.md` (`Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.valorTotal`, `Atendimento.itens`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `ItemAtendimento.precoPraticado`, `StatusAtendimento.AGENDADO`) (depende de T003, T005, T008)
- [X] T011 [US1] Criar `AtendimentoController` em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` expondo `POST /atendimentos` com `@Valid @RequestBody AtendimentoRequest`, header `Location: /atendimentos/{id}`, retorno HTTP `201 Created` com `AtendimentoResponse` e metadados OpenAPI (`@Tag`, `@SecurityRequirement`) conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T010)
- [X] T012 [US1] Criar `AtendimentoExceptionHandler` (`@RestControllerAdvice(assignableTypes = AtendimentoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java` mapeando `InvalidAgendaFilterException` e `MethodArgumentTypeMismatchException` para HTTP `400 Bad Request` no formato `ApiErrorResponse` conforme `specs/006-criacao-listagem-atendimentos/data-model.md` (depende de T009, T011)

### Tests for User Story 1

- [X] T013 [P] [US1] Criar `AtendimentoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoServiceTest.java` cobrindo o fluxo `criar` (serviço único, múltiplos serviços, serviço repetido, `status = AGENDADO`, cópia de `precoPadrao` com escala 2 para `precoPraticado`, soma exata em `valorTotal` e atomicidade sem persistência parcial quando cliente ou qualquer serviço é inexistente, inativo ou de outra profissional) (depende de T010)
- [X] T014 [P] [US1] Criar `AtendimentoControllerSecurityAndIsolationTest` (`@WebMvcTest` com `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `AtendimentoService` e `AtendimentoExceptionHandler`) em `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoControllerSecurityAndIsolationTest.java` validando `POST /atendimentos` (`201 Created` + `Location`, ignorância de `usuarioId` e `status` arbitrários no JSON, `401` sem JWT e `404` para cliente ou serviço indisponível) (depende de T011, T012)
- [X] T015 [P] [US1] Criar `AtendimentoContractAndErrorHandlingTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoContractAndErrorHandlingTest.java` validando contratos JSON `camelCase` de `POST /atendimentos`, não exposição de entidades JPA nem `usuarioId`, e `ApiErrorResponse`/`fieldErrors` padronizados (`400` para campos obrigatórios ausentes, `servicos` vazio, elemento nulo, `servicoId` nulo e JSON/`dataHora` malformados, com zero `500`) conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T011, T012)

**Checkpoint**: User Story 1 funcional e testável de forma independente como incremento MVP de agendamento de atendimentos.

---

## Phase 4: User Story 2 - Listagem Cronológica da Agenda por Data ou Período (Priority: P1)

**Goal**: Permitir que a cabeleireira autenticada liste seus atendimentos em ordem cronológica crescente por `dataHora` (`GET /atendimentos`), sem filtros ou filtrando opcionalmente por data específica (`?data=YYYY-MM-DD`) ou intervalo de período (`?inicio=YYYY-MM-DD&fim=YYYY-MM-DD`), com rejeição padronizada `400 Bad Request` para filtros inválidos ou conflitantes.

**Independent Test**: Executar `GET /atendimentos` sem filtros, por `data` específica (incluindo extremos `00:00:00` e `23:59:59`), por `inicio`/`fim` (`inicio == fim` e faixa semanal), sem correspondências (`[]`) e com filtros inconsistentes/malformados (`400`), validando ordenação cronológica crescente, presença de `cliente` resumida e `itens` vinculados e restrição estrita à cabeleireira autenticada.

### Implementation for User Story 2

- [X] T016 [US2] Implementar `listar(LocalDate data, LocalDate inicio, LocalDate fim)` (`@Transactional(readOnly = true)`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` validando exclusividade mútua (`data` vs `inicio`/`fim`), completude do período e `inicio <= fim` via `InvalidAgendaFilterException`, convertendo datas para intervalos semiabertos `[início, fimExclusivo)` e consultando `AtendimentoRepository` conforme `specs/006-criacao-listagem-atendimentos/data-model.md` e `specs/006-criacao-listagem-atendimentos/research.md` (depende de T009, T010)
- [X] T017 [US2] Adicionar o endpoint `GET /atendimentos` com `@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` para `data`, `inicio` e `fim` retornando HTTP `200 OK` e `List<AtendimentoResponse>` em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T011, T016)

### Tests for User Story 2

- [X] T018 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoServiceTest.java` cobrindo `listar` sem filtros, filtro por `data` (incluindo extremos `00:00:00` e `23:59:59`), filtro por `inicio`/`fim` (`inicio == fim` e faixa semanal), ordenação cronológica crescente, retorno vazio sem erro e `InvalidAgendaFilterException` para `inicio > fim`, intervalo incompleto ou `data` combinada com `inicio`/`fim` (depende de T013, T016)
- [X] T019 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoContractAndErrorHandlingTest.java` cobrindo contratos HTTP de `GET /atendimentos` (`200 OK` com `cliente` resumida e `itens`, e `400 Bad Request` padronizado em `ApiErrorResponse` para data malformada, intervalo incompleto, `inicio > fim` e combinação `data` + `inicio`/`fim`) conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T015, T017)

**Checkpoint**: User Stories 1 e 2 funcionam de forma independente para agendar e listar a agenda diária/semanal.

---

## Phase 5: User Story 4 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras na Agenda (Priority: P1)

**Goal**: Garantir em todas as rotas de agendamento e listagem a exigência de token JWT válido (`401 Unauthorized` stateless sem `HttpSession`) e o isolamento estrito entre cabeleireiras distintas (`404 Not Found` anti-enumeração para vínculos cruzados em `POST /atendimentos` e zero vazamento em `GET /atendimentos`).

**Independent Test**: Executar a matriz de segurança e isolamento em `AtendimentoControllerSecurityAndIsolationTest` com duas profissionais autenticadas (**Cabeleireira A** e **Cabeleireira B**) e solicitações sem token, com token malformado, assinatura inválida ou expirado, comprovando `401` antes da regra de negócio, zero `HttpSession`, bloqueio `404` sem gravação parcial ao agendar com cliente ou serviço de B e listagens totalmente isoladas.

### Tests for User Story 4

- [X] T020 [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoControllerSecurityAndIsolationTest.java` com matriz completa de proteção JWT (`401` sem header, token malformado, assinatura inválida e token expirado; zero `HttpSession`) e isolamento multi-cabeleireira entre **Cabeleireira A** e **Cabeleireira B** em `POST /atendimentos` (tentativa com cliente de B, serviço de B e mistura de serviço de A com serviço de B retornando `404 Not Found` sem gravação parcial) e em `GET /atendimentos` (geral, `?data=` e `?inicio=&fim=` nos mesmos dias e horários sem vazamento cruzado) conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T014, T017)

**Checkpoint**: Segurança stateless e isolamento multi-cabeleireira comprovados para criação e listagem da agenda.

---

## Phase 6: User Story 3 - Consulta Detalhada de Atendimento por Identificador (Priority: P2)

**Goal**: Permitir que a cabeleireira autenticada consulte individualmente todos os detalhes de um atendimento próprio (`GET /atendimentos/{id}`), preservando leitura histórica mesmo após inativação lógica posterior de cliente ou serviço e bloqueando acessos cruzados ou inexistentes com `404 Not Found` anti-enumeração.

**Independent Test**: Executar `GET /atendimentos/{id}` para atendimento próprio (inclusive após reajuste de preço ou inativação lógica posterior de cliente/serviço), para `{id}` não numérico (`400 Bad Request`), sem credencial (`401 Unauthorized`) e para ID inexistente ou pertencente a outra cabeleireira (`404 Not Found` anti-enumeração).

### Implementation for User Story 3

- [X] T021 [US3] Implementar `buscarPorId(Long id)` (`@Transactional(readOnly = true)`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` resolvendo a posse via `DomainOwnershipGuard.requireOwned(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId), "Atendimento")` e preservando leitura histórica mesmo após inativação lógica posterior de cliente ou serviço conforme `specs/006-criacao-listagem-atendimentos/data-model.md` (depende de T010)
- [X] T022 [US3] Adicionar o endpoint `GET /atendimentos/{id}` retornando HTTP `200 OK` e `AtendimentoResponse` em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` conforme `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml` (depende de T011, T021)

### Tests for User Story 3

- [X] T023 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoServiceTest.java` cobrindo `buscarPorId` para atendimento próprio (inclusive com cliente ou serviço inativado após o agendamento e preço praticado preservado após reajuste no catálogo) e `DomainResourceNotFoundException` para ID inexistente ou de outra profissional (depende de T018, T021)
- [X] T024 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoControllerSecurityAndIsolationTest.java` e `backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoContractAndErrorHandlingTest.java` cobrindo `GET /atendimentos/{id}` (`200 OK` com leitura histórica preservada, `400 Bad Request` para `{id}` inválido no path, `401` sem JWT e `404 Not Found` anti-enumeração para ID inexistente ou pertencente a outra cabeleireira) (depende de T019, T020, T022)

**Checkpoint**: Todas as histórias de usuário (`US1`, `US2`, `US4` e `US3`) estão implementadas e verificadas de ponta a ponta.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Execução integral da suíte Maven, verificação de aderência ao contrato OpenAPI, auditoria de fronteira modular e validação dos cenários do `quickstart.md`.

- [X] T025 Executar a suíte completa `.\mvnw.cmd test` em `backend/` confirmando aprovação de 100% dos testes de `agenda`, `catalogo`, `cliente`, `auth` (incluindo `MultiTenantDomainIsolationTest` e `Semana2EndToEndIntegrationTest`) e `domain` (`DomainEntitiesMappingTest`) sem regressões (depende de T023, T024)
- [X] T026 [P] Auditar a conformidade dos endpoints implementados com `specs/006-criacao-listagem-atendimentos/contracts/atendimentos-api.yaml`, confirmar a preservação dos cinco módulos em `backend/src/main/java/com/br/lfp/jujubas/` (`auth/`, `cliente/`, `catalogo/` e `financeiro/` inalterados) e validar os cenários de `specs/006-criacao-listagem-atendimentos/quickstart.md` (depende de T025)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — inicia imediatamente (`T001`, `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` a `T009`).
- **User Story 1 — Agendamento (Phase 3, P1 🎯 MVP)**: Depende de Phase 2 completa (`T003`–`T009`).
- **User Story 2 — Listagem por Data/Período (Phase 4, P1)**: Depende de `T009`, `T010` e `T011` (US1) por compartilhar `AtendimentoService` e `AtendimentoController`.
- **User Story 4 — Segurança e Isolamento (Phase 5, P1)**: Depende de `T014` e `T017` para validar a matriz completa de proteção JWT e isolamento multi-cabeleireira sobre `POST /atendimentos` e `GET /atendimentos`.
- **User Story 3 — Detalhamento por ID (Phase 6, P2)**: Depende de `T010`, `T011`, `T018`, `T019` e `T020`.
- **Polish (Phase 7)**: Depende de todas as fases anteriores concluídas (`T001`–`T024`).

### User Story Dependencies

- **US1 (P1)**: Independente após Phase 2 — entrega o incremento MVP (`POST /atendimentos`).
- **US2 (P1)**: Incrementa `AtendimentoService` e `AtendimentoController` iniciados na US1; testável de forma independente para listagem geral, `?data=` e `?inicio=&fim=`.
- **US4 (P1)**: Valida transversalmente autenticação stateless (`401`) e isolamento multi-cabeleireira (`404` anti-enumeração) sobre criação e listagem.
- **US3 (P2)**: Incrementa `AtendimentoService` e `AtendimentoController` com `GET /atendimentos/{id}`, incluindo preservação de leitura histórica após inativação lógica posterior.

### Within Each User Story

- Evolução de serviço (`AtendimentoService`) antes de exposição no controller (`AtendimentoController`).
- Controller e handler de exceções (`AtendimentoExceptionHandler`) antes dos testes `@WebMvcTest`.
- Validação de isolamento e de erros padronizados (`ApiErrorResponse`) concluída antes de avançar para a fase seguinte.

### Parallel Opportunities

- **Phase 1**: `T001` e `T002` podem executar em paralelo.
- **Phase 2**: `T003`, `T004`, `T006`, `T007` e `T009` podem executar em paralelo por atuarem em arquivos distintos; `T005` inicia após `T004` e `T008` após `T006`–`T007`.
- **Phase 3 (US1)**: `T013` (`AtendimentoServiceTest`) após `T010`, e `T014` (`AtendimentoControllerSecurityAndIsolationTest`) + `T015` (`AtendimentoContractAndErrorHandlingTest`) após `T012`, podem ser escritos em paralelo.
- **Phase 4 (US2)**: `T018` (`AtendimentoServiceTest`) e `T019` (`AtendimentoContractAndErrorHandlingTest`) podem executar em paralelo após `T017`.
- **Phase 6 (US3)**: `T023` (`AtendimentoServiceTest`) e `T024` (testes WebMvc/contrato) podem executar em paralelo após `T022`.

---

## Parallel Examples

```text
# Phase 2: tarefas paralelas em arquivos distintos
Task: "T003 [P] Estender AtendimentoRepository em backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java"
Task: "T004 [P] Criar ItemAtendimentoRequest em backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoRequest.java"
Task: "T006 [P] Criar ClienteResumoResponse em backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ClienteResumoResponse.java"
Task: "T007 [P] Criar ItemAtendimentoResponse em backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoResponse.java"
Task: "T009 [P] Criar InvalidAgendaFilterException em backend/src/main/java/com/br/lfp/jujubas/agenda/exception/InvalidAgendaFilterException.java"

# Phase 3 (US1, após T012): testes paralelos em arquivos distintos
Task: "T013 [P] [US1] Criar AtendimentoServiceTest em backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoServiceTest.java"
Task: "T014 [P] [US1] Criar AtendimentoControllerSecurityAndIsolationTest em backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoControllerSecurityAndIsolationTest.java"
Task: "T015 [P] [US1] Criar AtendimentoContractAndErrorHandlingTest em backend/src/test/java/com/br/lfp/jujubas/agenda/AtendimentoContractAndErrorHandlingTest.java"
```

---

## Implementation Strategy

### MVP First (Phase 1 + Phase 2 + User Story 1)

1. Concluir Phase 1 (`T001`–`T002`) verificando entidades e fronteiras modulares.
2. Concluir Phase 2 (`T003`–`T009`) consolidando queries `JOIN FETCH` em `AtendimentoRepository`, DTOs `record` e `InvalidAgendaFilterException`.
3. Concluir Phase 3 (`T010`–`T015`) entregando `POST /atendimentos` com validação cruzada de cliente/serviços, `status = AGENDADO`, cálculo inicial de valores e suítes de teste.
4. **STOP and VALIDATE**: Executar `.\mvnw.cmd test` em `backend/` validando criação atômica, contratos `camelCase`, segurança JWT e anti-enumeração.

### Incremental Delivery

1. Setup + Foundational → consultas, DTOs e exceção de filtro prontos.
2. US1 (`POST /atendimentos`) → MVP de agendamento validado e isolado.
3. US2 (`GET /atendimentos`) → listagem cronológica geral, diária (`?data=`) e por período (`?inicio=&fim=`).
4. US4 → matriz transversal de segurança JWT (`401`) e isolamento multi-cabeleireira (`404`).
5. US3 (`GET /atendimentos/{id}`) → detalhamento unitário com leitura histórica preservada.
6. Polish (`T025`–`T026`) → suíte Maven completa verde e auditoria contra `atendimentos-api.yaml` e `quickstart.md`.

### Parallel Team Strategy

1. Equipe conclui Setup (`T001`–`T002`).
2. Na Phase 2, um desenvolvedor estende `AtendimentoRepository` (`T003`) e cria `InvalidAgendaFilterException` (`T009`), enquanto outro implementa os DTOs (`T004`–`T008`).
3. Na sequência, um desenvolvedor evolui `AtendimentoService` + `AtendimentoController` incrementalmente (`US1` → `US2` → `US3`), enquanto outro mantém em paralelo `AtendimentoServiceTest`, `AtendimentoControllerSecurityAndIsolationTest` e `AtendimentoContractAndErrorHandlingTest` (`US1` → `US2` → `US4` → `US3`).

---

## Notes

- `[P]` indica tarefas que alteram arquivos independentes sem dependência de tarefas em andamento.
- `[US1]`, `[US2]`, `[US4]` e `[US3]` garantem rastreabilidade direta com as histórias de usuário de `specs/006-criacao-listagem-atendimentos/spec.md`.
- Todos os artefatos de produção e testes desta entrega permanecem estritamente confinados em `backend/src/main/java/com/br/lfp/jujubas/agenda/` e `backend/src/test/java/com/br/lfp/jujubas/agenda/`.
- Os quatro métodos originais de `AtendimentoRepository` criados no card `[S2-01]` devem ser mantidos para preservar a execução de `MultiTenantDomainIsolationTest`.
- Nenhuma nova migration Flyway é criada neste card (`V1`, `V2` e `V3` permanecem intactas).
