---
description: "Lista de tarefas executáveis para implementação do card [S3-04] — Ficha Técnica e Histórico Cronológico por Cliente com isolamento de domínio por cabeleireira"
---

# Tasks: Ficha Técnica e Histórico Cronológico por Cliente

**Input**: Design documents from `/specs/009-ficha-tecnica-historico-cliente/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/ficha-tecnica-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `agenda` (`entity`, `service`, `repository`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-014 e Definition of Done) e precedem a implementação nas histórias de usuário.

**Organization**: As tarefas estão agrupadas por história de usuário (`US1` a `US4`, na ordem de prioridade definida em `spec.md`: `US1` P1, `US2` P1, `US3` P1 e `US4` P2) para permitir implementação, teste e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência das classes existentes nos módulos `agenda`, `cliente` e `auth` e auditoria das fronteiras do Monólito Modular e do schema Flyway antes da implementação da ficha técnica e do histórico por cliente.

- [X] T001 Verificar a aderência das classes existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/DomainOwnershipGuard.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java` às definições canônicas de `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.valorTotal`, `Atendimento.anotacoesTecnicas`, `Atendimento.itens`, `ItemAtendimentoResponse.id`, `ItemAtendimentoResponse.servicoId`, `ItemAtendimentoResponse.categoria`, `ItemAtendimentoResponse.nomeVariacao`, `ItemAtendimentoResponse.precoPraticado`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`, bem como as suítes existentes `[S3-01]`, `[S3-02]` e `[S3-03]` em `backend/src/test/java/com/br/lfp/jujubas/agenda/` e as suítes em `backend/src/test/java/com/br/lfp/jujubas/cliente/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Criação dos DTOs dedicados compartilhados pelas histórias de usuário do módulo `agenda`, sem expor entidades JPA diretamente.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Criar o record `AtualizarAnotacoesTecnicasRequest` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtualizarAnotacoesTecnicasRequest.java` conforme a definição canônica de `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`AtualizarAnotacoesTecnicasRequest.anotacoesTecnicas`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R4)
- [X] T004 [P] Criar o record `HistoricoAtendimentoClienteResponse` com factory estática `from(Atendimento)` (ordenando itens deterministicamente por `ItemAtendimento::getId` ASC com `nullsLast` e reutilizando `ItemAtendimentoResponse::from`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/HistoricoAtendimentoClienteResponse.java` conforme as definições canônicas de `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`HistoricoAtendimentoClienteResponse.id`, `HistoricoAtendimentoClienteResponse.dataHora`, `HistoricoAtendimentoClienteResponse.status`, `HistoricoAtendimentoClienteResponse.valorTotal`, `HistoricoAtendimentoClienteResponse.anotacoesTecnicas`, `HistoricoAtendimentoClienteResponse.itens`, `ItemAtendimentoResponse.id`, `ItemAtendimentoResponse.servicoId`, `ItemAtendimentoResponse.categoria`, `ItemAtendimentoResponse.nomeVariacao`, `ItemAtendimentoResponse.precoPraticado`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R4)

**Checkpoint**: DTOs de entrada e saída prontos — as histórias de usuário podem iniciar.

---

## Phase 3: User Story 1 - Registro e Edição de Anotações Técnicas no Atendimento (Priority: P1) 🎯 MVP

**Goal**: Permitir que a cabeleireira autenticada registre, edite (incluindo textos longos multilinha e pós-conclusão) e limpe `anotacoesTecnicas` em qualquer atendimento próprio via `PATCH /atendimentos/{id}/anotacoes-tecnicas`, preservando integralmente `status`, `dataHora`, `cliente`, `itens`, `precoPraticado` e `valorTotal`, e garantir compatibilidade com `PATCH /atendimentos/{id}/concluir` (`[S3-03]`) preservando anotações pré-existentes quando omitidas.

**Independent Test**: Executar `AtendimentoFichaTecnicaDomainTest`, `AtendimentoFichaTecnicaServiceTest` e `AtendimentoFichaTecnicaContractTest` registrando, editando (inclusive pós-conclusão e com texto longo multilinha) e limpando anotações técnicas em atendimentos próprios, e concluindo um atendimento com anotações pré-existentes omitindo o campo, confirmando preservação integral de itens e valores e `@Transactional(readOnly = false)`.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US1**

- [X] T005 [P] [US1] Criar `AtendimentoFichaTecnicaDomainTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoFichaTecnicaDomainTest.java` cobrindo `Atendimento.atualizarAnotacoesTecnicas(String)` (texto simples com `trim`, texto longo multilinha com acentuação, proporções e caracteres especiais, `null`/string vazia/espaços normalizados para `null`, edição em `AGENDADO`, `CONCLUIDO` e `CANCELADO` preservando `status`, `dataHora`, `cliente`, `itens`, `precoPraticado` e `valorTotal`) e o refinamento de `Atendimento.concluir(String)` (`null` preservando anotação pré-existente, texto sobrescrevendo com `trim`, vazio/espaços limpando para `null`)
- [X] T006 [P] [US1] Criar `AtendimentoFichaTecnicaServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoFichaTecnicaServiceTest.java` cobrindo `AtendimentoService.atualizarAnotacoesTecnicas` (`@Transactional(readOnly = false)`, salvar/editar/limpar, preservação de itens/preços/total/status, única chamada a `findWithDetalhesByIdAndUsuarioId` e `save`) e `AtendimentoService.concluir` preservando anotações pré-existentes quando request ou campo for omitido (depende de T003)
- [X] T007 [P] [US1] Criar `AtendimentoFichaTecnicaContractTest` (`@WebMvcTest(controllers = AtendimentoController.class)`) em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoFichaTecnicaContractTest.java` cobrindo `PATCH /atendimentos/{id}/anotacoes-tecnicas` (`200 OK` ao salvar, editar pós-conclusão, enviar texto longo e limpar com `null`/`""`/espaços; `400 Bad Request` para `{id}` inválido, JSON malformado e corpo ausente; `415 Unsupported Media Type`) e compatibilidade em `PATCH /atendimentos/{id}/concluir` conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T003)

### Implementation for User Story 1

- [X] T008 [US1] Implementar `atualizarAnotacoesTecnicas(String anotacoesTecnicas)`, o auxiliar privado `normalizarAnotacoesTecnicas(String valor)` e refinar `concluir(String anotacoesTecnicas)` (preservando `anotacoesTecnicas` pré-existentes quando o parâmetro for `null`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java` conforme `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.anotacoesTecnicas`, `Atendimento.status`, `Atendimento.dataHora`, `Atendimento.cliente`, `Atendimento.valorTotal`, `Atendimento.itens`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R3) (depende de T005, T006, T007)
- [X] T009 [US1] Implementar `@Transactional public AtendimentoResponse atualizarAnotacoesTecnicas(Long id, AtualizarAnotacoesTecnicasRequest request)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` resolvendo a cabeleireira via `AuthenticatedUserProvider`, buscando com `findWithDetalhesByIdAndUsuarioId` + `DomainOwnershipGuard.requireOwned`, invocando `atendimento.atualizarAnotacoesTecnicas(...)`, persistindo com `save` e retornando `AtendimentoResponse.from(salvo)` conforme `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.anotacoesTecnicas`, `AtualizarAnotacoesTecnicasRequest.anotacoesTecnicas`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R6) (depende de T003, T008)
- [X] T010 [US1] Adicionar o endpoint `@PatchMapping("/{id}/anotacoes-tecnicas")` com `@Valid @RequestBody AtualizarAnotacoesTecnicasRequest`, anotações OpenAPI (`@Operation`, `@ApiResponses` para `200`, `400`, `401`, `404`, `415`) e atualizar a descrição OpenAPI de `@PatchMapping("/{id}/concluir")` (nota de compatibilidade `[S3-04]`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T009)

**Checkpoint**: User Story 1 (MVP) funcional e testada — registro, edição pós-atendimento e limpeza de `anotacoesTecnicas` com compatibilidade total com `concluir`.

---

## Phase 4: User Story 2 - Consulta do Histórico Cronológico Completo (Ficha Técnica) por Cliente (Priority: P1)

**Goal**: Disponibilizar `GET /clientes/{clienteId}/historico` (exposto por `ClienteHistoricoController` dentro de `agenda.controller`, preservando zero dependências circulares com `cliente`) retornando todos os atendimentos da cliente em ordem cronológica decrescente (`dataHora DESC, id DESC`), com carregamento consolidado anti-`N+1` (`DISTINCT` + `LEFT JOIN FETCH`), lista vazia (`[]`) quando não houver atendimentos e acesso preservado mesmo para clientes próprias inativadas logicamente.

**Independent Test**: Executar `AtendimentoHistoricoQueryContractTest`, os testes de histórico em `AtendimentoFichaTecnicaServiceTest` e os cenários de `GET /clientes/{clienteId}/historico` em `AtendimentoFichaTecnicaContractTest`, comprovando ordenação decrescente, completude dos itens e `precoPraticado`, resposta `200 OK` com `[]` para cliente sem atendimentos, leitura de cliente inativada logicamente e ausência de `N+1` ou vazamento de entidades.

### Tests for User Story 2

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US2**

- [X] T011 [P] [US2] Criar `AtendimentoHistoricoQueryContractTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/repository/AtendimentoHistoricoQueryContractTest.java` validando a anotação `@Query` de `findHistoricoWithItensByClienteIdAndUsuarioId` (`DISTINCT`, `LEFT JOIN FETCH a.itens`, `LEFT JOIN FETCH i.servico`, `a.usuario.id = :usuarioId`, `a.cliente.id = :clienteId`, `ORDER BY a.dataHora DESC, a.id DESC`) e a ordenação determinística de itens em `HistoricoAtendimentoClienteResponse.from(Atendimento)` (depende de T004)
- [X] T012 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoFichaTecnicaServiceTest.java` cobrindo `AtendimentoService.listarHistoricoPorCliente(clienteId, null, null)` (`@Transactional(readOnly = true)`, ordem decrescente, retorno `[]` para cliente válida sem atendimentos, cliente própria inativada logicamente permanecendo consultável, e preservação de `precoPraticado`, `categoria` e `nomeVariacao` após reajuste ou inativação no catálogo) (depende de T004, T009)

### Implementation for User Story 2

- [X] T013 [US2] Adicionar a query JPQL consolidada `findHistoricoWithItensByClienteIdAndUsuarioId(Long clienteId, Long usuarioId)` com `SELECT DISTINCT a FROM Atendimento a LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico WHERE a.usuario.id = :usuarioId AND a.cliente.id = :clienteId ORDER BY a.dataHora DESC, a.id DESC` em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.itens`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R5) (depende de T011)
- [X] T014 [US2] Implementar `@Transactional(readOnly = true) public List<HistoricoAtendimentoClienteResponse> listarHistoricoPorCliente(Long clienteId, StatusAtendimento status, Boolean apenasComAnotacoes)` (caminho padrão sem filtros) em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java`, validando posse via `clienteRepository.findByIdAndUsuarioId(clienteId, usuarioId)` + `DomainOwnershipGuard.requireOwned` antes de invocar `atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(clienteId, usuarioId)`, conforme `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.usuario`, `Atendimento.cliente`, `HistoricoAtendimentoClienteResponse.id`, `HistoricoAtendimentoClienteResponse.dataHora`, `HistoricoAtendimentoClienteResponse.status`, `HistoricoAtendimentoClienteResponse.valorTotal`, `HistoricoAtendimentoClienteResponse.anotacoesTecnicas`, `HistoricoAtendimentoClienteResponse.itens`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R5, R6) (depende de T012, T013)
- [X] T015 [US2] Criar `ClienteHistoricoController` (`@RestController`, `@RequestMapping("/clientes")`, `@GetMapping("/{clienteId}/historico")`, `@Tag(name = "Clientes", ...)`, `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`, anotações OpenAPI para `200`, `400`, `401`, `404`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/ClienteHistoricoController.java` e expandir `@RestControllerAdvice(assignableTypes = { AtendimentoController.class, ClienteHistoricoController.class })` em `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java` conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` e `specs/009-ficha-tecnica-historico-cliente/research.md` (R2, R6) (depende de T014)
- [X] T016 [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoFichaTecnicaContractTest.java` adicionando `ClienteHistoricoController` ao `@WebMvcTest` e cobrindo `GET /clientes/{clienteId}/historico` (`200 OK` com lista ordenada decrescente, procedimentos/`precoPraticado` e ausência de dados de `usuario`/entidades JPA; `200 OK` com lista vazia `[]`; `400 Bad Request` para `clienteId` inválido) conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T015)

**Checkpoint**: User Stories 1 e 2 funcionais — edição de anotações técnicas e consulta consolidada do histórico completo da cliente prontas sem dependências circulares.

---

## Phase 5: User Story 3 - Isolamento Estrito de Domínio e Segurança na Ficha Técnica e no Histórico (Priority: P1)

**Goal**: Comprovar que ambas as rotas exigem autenticação JWT válida (`401 Unauthorized`), aplicam defesa em profundidade (validação prévia de posse + filtro explícito `usuarioId` nas queries) e retornam `404 Not Found` uniforme (anti-enumeração) para atendimentos ou clientes inexistentes ou pertencentes a outra cabeleireira.

**Independent Test**: Executar os cenários de segurança e isolamento em `AtendimentoFichaTecnicaServiceTest` e `AtendimentoFichaTecnicaContractTest` validando bloqueio `401` (sem token, inválido e expirado), `404` idêntico entre ID inexistente e acesso cruzado em escrita e leitura, e não execução de `save`/query de atendimentos em tentativas não autorizadas.

### Tests for User Story 3

- [X] T017 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoFichaTecnicaServiceTest.java` cobrindo atendimento inexistente ou de outra cabeleireira em `atualizarAnotacoesTecnicas` (`DomainResourceNotFoundException`, `save` nunca chamado), cliente inexistente ou de outra cabeleireira em `listarHistoricoPorCliente` (`DomainResourceNotFoundException` antes de consultar `atendimentoRepository`, garantindo zero chamadas a `atendimentoRepository`) e verificação explícita de defesa em profundidade com `usuarioId` propagado para ambos os repositórios (depende de T014)
- [X] T018 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoFichaTecnicaContractTest.java` cobrindo `401 Unauthorized` (token ausente, inválido e expirado) e `404 Not Found` uniforme (mesmo status e mensagem anti-enumeração para ID inexistente e acesso cruzado) tanto em `PATCH /atendimentos/{id}/anotacoes-tecnicas` quanto em `GET /clientes/{clienteId}/historico` conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T016)

**Checkpoint**: Segurança stateless e isolamento estrito entre cabeleireiras comprovados em escrita e leitura.

---

## Phase 6: User Story 4 - Filtragem Opcional do Histórico Técnico da Cliente (Priority: P2)

**Goal**: Permitir filtrar opcionalmente `GET /clientes/{clienteId}/historico` por `status` (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) e por `apenasComAnotacoes` (`true`/`false`), combináveis entre si, mantendo por padrão o retorno integral do histórico cronológico decrescente e utilizando queries JPQL fortemente tipadas (seguras para PostgreSQL).

**Independent Test**: Executar os testes de contrato de query em `AtendimentoHistoricoQueryContractTest`, os testes de despacho em `AtendimentoFichaTecnicaServiceTest` e os cenários de query params em `AtendimentoFichaTecnicaContractTest` cobrindo todas as 4 combinações de filtro, lista vazia `[]` sem correspondências e `400 Bad Request` para parâmetros inválidos.

### Tests for User Story 4

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US4**

- [X] T019 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/repository/AtendimentoHistoricoQueryContractTest.java` validando as anotações `@Query` dos 3 métodos filtrados (`findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus`, `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId` e `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus`) quanto a `DISTINCT`, `LEFT JOIN FETCH a.itens`, `LEFT JOIN FETCH i.servico`, `a.usuario.id = :usuarioId`, `a.cliente.id = :clienteId`, `a.status = :status`, `a.anotacoesTecnicas IS NOT NULL AND TRIM(a.anotacoesTecnicas) <> ''` e `ORDER BY a.dataHora DESC, a.id DESC` (depende de T013)
- [X] T020 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoFichaTecnicaServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoFichaTecnicaContractTest.java` cobrindo as 4 combinações de filtro (`status`, `apenasComAnotacoes=true`, `apenasComAnotacoes=false`, ambos combinados), retorno `200 OK` com `[]` quando nenhum atendimento corresponder e `400 Bad Request` para `status` desconhecido ou `apenasComAnotacoes` inválido conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T016)

### Implementation for User Story 4

- [X] T021 [US4] Adicionar as 3 queries JPQL consolidadas filtradas (`findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus`, `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId` e `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme `specs/009-ficha-tecnica-historico-cliente/data-model.md` (`Atendimento.status`, `Atendimento.anotacoesTecnicas`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.id`) e `specs/009-ficha-tecnica-historico-cliente/research.md` (R5) (depende de T019)
- [X] T022 [US4] Completar o despacho condicional entre as 4 queries consolidadas em `AtendimentoService.listarHistoricoPorCliente` (`backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java`) e confirmar os `@RequestParam(required = false)` (`status`, `apenasComAnotacoes`) e documentação OpenAPI em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/ClienteHistoricoController.java` conforme `specs/009-ficha-tecnica-historico-cliente/contracts/ficha-tecnica-api.yaml` (depende de T020, T021)

**Checkpoint**: Filtros opcionais do histórico técnico concluídos, fortemente tipados e validados.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Execução completa da suíte Maven, verificação de ausência de dependências circulares, aderência ao `quickstart.md` e auditoria final do escopo modular.

- [X] T023 Executar `.\mvnw.cmd test` em `backend/` garantindo 100% de sucesso (novas suítes espelhadas `entity`, `service`, `repository` e `controller` + regressão completa de `[S3-01]`, `[S3-02]`, `[S3-03]`, `cliente/`, `catalogo/` e `auth/`), confirmar zero imports de `agenda` dentro de `backend/src/main/java/com/br/lfp/jujubas/cliente/`, revisar aderência aos cenários de `specs/009-ficha-tecnica-historico-cliente/quickstart.md` e auditar `git diff --stat` confirmando alterações restritas a `backend/src/{main,test}/java/com/br/lfp/jujubas/agenda/` (depende de T017, T018, T022)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — iniciar imediatamente (`T001`, `T002` em paralelo).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` e `T004` em paralelo).
- **User Story 1 (Phase 3 — P1 🎯 MVP)**: Depende de Phase 2 (`T005`, `T006`, `T007` em paralelo → `T008` → `T009` → `T010`).
- **User Story 2 (Phase 4 — P1)**: Depende de `T004` e `T009` (`T011`, `T012` em paralelo → `T013` → `T014` → `T015` → `T016`).
- **User Story 3 (Phase 5 — P1)**: Depende de `T014` e `T016` (`T017` e `T018` em paralelo).
- **User Story 4 (Phase 6 — P2)**: Depende de `T013` e `T016` (`T019` e `T020` em paralelo → `T021` → `T022`; pode rodar em paralelo com US3).
- **Polish (Phase 7)**: Depende de `T017`, `T018` e `T022` (`T023`).

### User Story Dependencies

- **User Story 1 (P1)**: Independente após Phase 2 (MVP viável isolado).
- **User Story 2 (P1)**: Reutiliza `AtendimentoService` (após `T009`) e `HistoricoAtendimentoClienteResponse` (`T004`), mas é testável de forma independente.
- **User Story 3 (P1)**: Blinda e comprova segurança/isolamento sobre as rotas entregues em US1 e US2.
- **User Story 4 (P2)**: Evolui diretamente a consulta entregue em US2 com filtros opcionais combináveis.

### Parallel Opportunities

- **Setup**: `T001` ∥ `T002`
- **Foundational**: `T003` ∥ `T004`
- **US1 (Tests)**: `T005` ∥ `T006` ∥ `T007`
- **US2 (Tests)**: `T011` ∥ `T012`
- **US3 & US4 (Tests)**: `T017` ∥ `T018` ∥ `T019` ∥ `T020`

---

## Parallel Example: User Story 1 & User Story 2

```text
# Foundational em paralelo (arquivos distintos):
T003 -> backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtualizarAnotacoesTecnicasRequest.java
T004 -> backend/src/main/java/com/br/lfp/jujubas/agenda/dto/HistoricoAtendimentoClienteResponse.java

# Escrever testes de US1 em paralelo (arquivos distintos):
T005 -> backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoFichaTecnicaDomainTest.java
T006 -> backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoFichaTecnicaServiceTest.java
T007 -> backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoFichaTecnicaContractTest.java

# Após T016, expandir testes de isolamento (US3) e filtros (US4) em paralelo:
T017 / T019 (repository/service) ∥ T018 / T020 (controller/service)
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Concluir Phase 1 (Setup) e Phase 2 (Foundational).
2. Concluir Phase 3 (User Story 1 — `PATCH /atendimentos/{id}/anotacoes-tecnicas` + compatibilidade com `PATCH /atendimentos/{id}/concluir`).
3. Validar independentemente as suítes de US1 (`entity`, `service`, `controller`).

### Incremental Delivery

1. Setup + Foundational → DTOs dedicados prontos (`AtualizarAnotacoesTecnicasRequest` e `HistoricoAtendimentoClienteResponse`).
2. US1 → registro, edição (texto longo e pós-conclusão) e limpeza de `anotacoesTecnicas` entregues e testados (MVP).
3. US2 → `GET /clientes/{clienteId}/historico` entregue sem dependências circulares e com query consolidada anti-`N+1`.
4. US3 → segurança stateless (`401`) e isolamento anti-enumeração (`404`) em defesa em profundidade comprovados em escrita e leitura.
5. US4 → filtros opcionais `status` e `apenasComAnotacoes` entregues com queries JPQL fortemente tipadas.
6. Polish (`T023`) → regressão completa via `.\mvnw.cmd test`, verificação de zero ciclo e auditoria final do diff.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependências pendentes.
- Nenhuma nova migration Flyway nem nova dependência em `backend/pom.xml` é necessária.
- Todas as alterações de produção e testes permanecem estritamente encapsuladas no módulo `agenda` (`src/main` e `src/test`), mantendo `cliente` sem qualquer dependência de `agenda`.
