---
description: "Lista de tarefas executáveis para implementação do card [S2-03] — CRUD completo do Catálogo de Serviços com isolamento de domínio por cabeleireira"
---

# Tasks: Gestão Completa do Catálogo de Serviços com Isolamento de Domínio

**Input**: Design documents from `/specs/004-crud-catalogo-servicos/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/servicos-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados de entidade/migration, serviço unitário e controller com segurança JWT real e isolamento multi-cabeleireira são obrigatórios neste card (`spec.md` SC-003 e Definition of Done) e acompanham cada história de usuário.

**Organization**: As tarefas estão organizadas por história de usuário em ordem de prioridade para permitir implementação e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US5`, `US4`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Evolução versionada do schema do catálogo de serviços para exclusão lógica e verificação da fronteira modular existente antes da implementação.

- [X] T001 Criar a migration Flyway `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql` adicionando a coluna descrita em `specs/004-crud-catalogo-servicos/data-model.md` (`Servico.ativo`) e o índice composto `idx_servico_usuario_ativo (usuario_id, ativo)` conforme `specs/004-crud-catalogo-servicos/research.md`
- [X] T002 [P] Verificar a integridade da estrutura modular de `backend/src/main/java/com/br/lfp/jujubas/catalogo/`, preservando inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/` e `backend/src/main/java/com/br/lfp/jujubas/cliente/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Evolução da entidade `Servico`, repositório escopado por proprietária, contratos de entrada/saída (`DTOs`), tratamento de erro de tipo no path e testes estruturais de base que bloqueiam todas as histórias de usuário.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 Evoluir `Servico` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/entity/Servico.java` preservando e alinhando os campos definidos em `specs/004-crud-catalogo-servicos/data-model.md` (`Servico.id`, `Servico.usuario`, `Servico.categoria`, `Servico.nomeVariacao`, `Servico.precoPadrao`, `Servico.diasRecorrencia`, `Servico.ativo`) com `@Builder.Default`, fallback `@PrePersist` e método `inativar()` (depende de T001)
- [X] T004 [P] Estender `ServicoRepository` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/repository/ServicoRepository.java` preservando os quatro métodos de `[S2-01]` e adicionando `findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase`, `findAllAtivosByUsuarioIdAndCategoriaIgnoreCase`, `buscarAtivosPorUsuarioENomeVariacao`, `buscarAtivosPorUsuarioCategoriaENomeVariacao` e `findByIdAndUsuarioIdAndAtivoTrue` conforme `specs/004-crud-catalogo-servicos/data-model.md` e `specs/004-crud-catalogo-servicos/research.md` (depende de T003)
- [X] T005 [P] Criar o record `ServicoRequest` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/dto/ServicoRequest.java` aplicando integralmente os campos e regras de `specs/004-crud-catalogo-servicos/data-model.md` (`ServicoRequest.categoria`, `ServicoRequest.nomeVariacao`, `ServicoRequest.precoPadrao`, `ServicoRequest.diasRecorrencia`)
- [X] T006 [P] Criar o record `ServicoResponse` com o método fábrica `from(Servico)` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/dto/ServicoResponse.java` projetando os campos definidos em `specs/004-crud-catalogo-servicos/data-model.md` (`ServicoResponse.id`, `ServicoResponse.categoria`, `ServicoResponse.nomeVariacao`, `ServicoResponse.precoPadrao`, `ServicoResponse.diasRecorrencia`) e omitindo dados da proprietária e estado interno (depende de T003)
- [X] T007 [P] Criar `ServicoExceptionHandler` (`@RestControllerAdvice(assignableTypes = ServicoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) em `backend/src/main/java/com/br/lfp/jujubas/catalogo/exception/ServicoExceptionHandler.java` mapeando `MethodArgumentTypeMismatchException` para HTTP `400 Bad Request` no formato `ApiErrorResponse` conforme `specs/004-crud-catalogo-servicos/research.md`
- [X] T008 [P] Criar `ServicoEntityAndMigrationTest` em `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoEntityAndMigrationTest.java` validando `Servico.ativo`, `@PrePersist`, `inativar()`, Bean Validation da entidade conforme `specs/004-crud-catalogo-servicos/data-model.md` e a estrutura da migration `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql` (depende de T001, T003)

**Checkpoint**: Fundação pronta — a implementação das histórias de usuário pode começar.

---

## Phase 3: User Story 1 - Cadastro de Novo Serviço no Catálogo da Cabeleireira (Priority: P1) 🎯 MVP

**Goal**: Permitir que a cabeleireira autenticada cadastre um novo serviço (`POST /servicos`) com campos obrigatórios e recorrência opcional validados, associando a propriedade automaticamente à profissional do token JWT (ignorando qualquer `usuarioId` externo) e retornando HTTP `201 Created` com `Location` e `ServicoResponse`.

**Independent Test**: Executar `POST /servicos` com token JWT válido enviando payload completo, payload mínimo sem `diasRecorrencia`, `precoPadrao` igual a zero, payload com `usuarioId` externo injetado e payloads inválidos, confirmando `201 Created` vinculado à profissional autenticada e `400 Bad Request` com `fieldErrors` padronizado via `ServicoServiceTest` e `ServicoControllerSecurityAndIsolationTest`.

### Implementation for User Story 1

- [X] T009 [US1] Criar `ServicoService` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/service/ServicoService.java` implementando `criar(ServicoRequest)` com resolução exclusiva da proprietária via `AuthenticatedUserProvider.getCurrentUserReference()`, normalização dos dados de `specs/004-crud-catalogo-servicos/data-model.md` (`ServicoRequest.categoria`, `ServicoRequest.nomeVariacao`, `ServicoRequest.precoPadrao`, `ServicoRequest.diasRecorrencia`) e persistência de `Servico.usuario` e `Servico.ativo` conforme `specs/004-crud-catalogo-servicos/data-model.md` (depende de T004, T005, T006)
- [X] T010 [US1] Criar `ServicoController` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/controller/ServicoController.java` expondo `POST /servicos` com `@Valid @RequestBody ServicoRequest`, header `Location: /servicos/{id}` e retorno HTTP `201 Created` com `ServicoResponse` conforme `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml` (depende de T007, T009)

### Tests for User Story 1

- [X] T011 [P] [US1] Criar `ServicoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoServiceTest.java` cobrindo o fluxo `criar` (com e sem `diasRecorrencia`, `precoPadrao` zero e positivo com escala monetária de 2 casas decimais, trim textual e vínculo exclusivo com a cabeleireira autenticada) (depende de T009)
- [X] T012 [P] [US1] Criar `ServicoControllerSecurityAndIsolationTest` (`@WebMvcTest` com `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ServicoService` e `ServicoExceptionHandler` reais) em `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java` testando `POST /servicos` (`201 Created` + `Location`, ignorância de `usuarioId` no JSON, `400 Bad Request` em erros de validação/precisão monetária/recorrência/JSON malformado e `401` sem JWT) (depende de T010)

**Checkpoint**: User Story 1 funcional e testável de forma independente como incremento MVP de cadastro de serviços no catálogo.

---

## Phase 4: User Story 2 - Listagem, Filtro por Categoria e Busca Rápida no Catálogo Próprio (Priority: P1)

**Goal**: Permitir que a cabeleireira autenticada liste seus serviços ativos ordenados por categoria e nome/variação e aplique filtros opcionais (`GET /servicos?categoria=...&busca=...`) isolados ou combinados de forma case-insensitive.

**Independent Test**: Executar `GET /servicos` sem filtros, com parâmetros em branco, com filtro por `categoria` em caixa mista, com busca parcial por `busca` em `nomeVariacao` e com ambos combinados, verificando ordenação determinística, restrição estrita aos serviços ativos da profissional autenticada e retorno de lista vazia `[]` quando sem correspondências.

### Implementation for User Story 2

- [X] T013 [US2] Implementar `listar(String categoria, String busca)` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/service/ServicoService.java` obtendo `usuarioId` via `AuthenticatedUserProvider.getCurrentUserId()`, normalizando filtros em branco e roteando entre as quatro consultas do repositório conforme `specs/004-crud-catalogo-servicos/data-model.md` e `specs/004-crud-catalogo-servicos/research.md` (depende de T009)
- [X] T014 [US2] Adicionar o endpoint `GET /servicos` com `@RequestParam(name = "categoria", required = false) String categoria` e `@RequestParam(name = "busca", required = false) String busca` retornando HTTP `200 OK` e `List<ServicoResponse>` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/controller/ServicoController.java` conforme `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml` (depende de T010, T013)

### Tests for User Story 2

- [X] T015 [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java` cobrindo `GET /servicos` sem filtros, parâmetros em branco, filtro case-insensitive por `categoria`, busca parcial por `nomeVariacao`, interseção `categoria` + `busca`, ordenação e retorno vazio sem erro (depende de T011, T012, T014)

**Checkpoint**: User Stories 1 e 2 funcionam de forma independente para cadastrar, listar agrupado por categoria e localizar serviços rapidamente.

---

## Phase 5: User Story 3 - Consulta Detalhada e Atualização de Serviço do Catálogo (Priority: P1)

**Goal**: Permitir que a cabeleireira autenticada consulte os detalhes de um serviço ativo próprio (`GET /servicos/{id}`) e atualize seus dados (`PUT /servicos/{id}`) com validação completa, preservação da propriedade original e sem alterar preços praticados em atendimentos passados.

**Independent Test**: Executar `GET /servicos/{id}` e `PUT /servicos/{id}` para serviço ativo da profissional autenticada (incluindo reajuste de preço padrão e preenchimento ou limpeza de `diasRecorrencia`), validando HTTP `200 OK` com `ServicoResponse`, rejeição `400 Bad Request` para dados inválidos ou `{id}` não numérico preservando o registro original, e `404 Not Found` para ID inexistente.

### Implementation for User Story 3

- [X] T016 [US3] Implementar `buscarPorId(Long id)` e `atualizar(Long id, ServicoRequest request)` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/service/ServicoService.java` resolvendo a posse via `DomainOwnershipGuard.requireOwned(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(...), "Serviço")` e atualizando `Servico.categoria`, `Servico.nomeVariacao`, `Servico.precoPadrao` e `Servico.diasRecorrencia` conforme `specs/004-crud-catalogo-servicos/data-model.md` sem alterar `Servico.usuario` nem preços históricos (depende de T009)
- [X] T017 [US3] Adicionar os endpoints `GET /servicos/{id}` e `PUT /servicos/{id}` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/controller/ServicoController.java` conforme `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml` (depende de T010, T016)

### Tests for User Story 3

- [X] T018 [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java` cobrindo `GET /servicos/{id}`, `PUT /servicos/{id}` (reajuste de preço, preenchimento e limpeza de `diasRecorrencia`, preservação de propriedade), validação `400 Bad Request`, erro `400` para `{id}` inválido no path e `404 Not Found` para ID inexistente (depende de T015, T017)

**Checkpoint**: User Stories 1, 2 e 3 operam de ponta a ponta sobre criação, listagem/filtragem, detalhamento e atualização.

---

## Phase 6: User Story 5 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras (Priority: P1)

**Goal**: Garantir em todas as rotas do catálogo a exigência de token JWT válido (`401 Unauthorized` stateless sem `HttpSession`) e o isolamento absoluto entre cabeleireiras distintas (`404 Not Found` anti-enumeração para registros de outra profissional).

**Independent Test**: Executar a matriz de segurança e isolamento em `ServicoControllerSecurityAndIsolationTest` com duas profissionais autenticadas (**Cabeleireira A** e **Cabeleireira B**) e solicitações sem token, com token malformado, assinatura inválida ou expirado, comprovando `401` antes da regra de negócio, zero `HttpSession`, listagem/filtragem isoladas e `404` em `GET`/`PUT /servicos/{id}` cruzados sem modificar dados da outra conta.

### Tests for User Story 5

- [X] T019 [US5] Expandir `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java` com matriz completa de proteção JWT (`401` sem header, token malformado, assinatura inválida e expirado; zero `HttpSession`), isolamento de `GET /servicos` (com e sem `?categoria=` e `?busca=`) entre Cabeleireira A e Cabeleireira B e bloqueio `404 Not Found` anti-enumeração em `GET /servicos/{id}` e `PUT /servicos/{id}` cruzados preservando intacto o registro da outra profissional conforme `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml` (depende de T018)

**Checkpoint**: Segurança stateless e isolamento multi-cabeleireira comprovados para todas as operações de leitura, criação e atualização.

---

## Phase 7: User Story 4 - Inativação Segura de Serviço Preservando Histórico (Priority: P2)

**Goal**: Permitir que a cabeleireira autenticada inative logicamente um serviço próprio (`DELETE /servicos/{id}` retornando `204 No Content`), excluindo-o das listagens, filtros e operações subsequentes sem remover fisicamente a linha da tabela e preservando integralmente históricos vinculados de atendimentos e valores financeiros.

**Independent Test**: Executar `DELETE /servicos/{id}` para um serviço ativo da profissional autenticada confirmando `204 No Content`, mudança de `Servico.ativo` para `false` sem chamada a `deleteById`, desaparecimento do serviço em `GET /servicos` (com ou sem filtros), retorno `404 Not Found` em `GET`/`PUT`/`DELETE` subsequentes e bloqueio `404` ao tentar inativar serviço de outra cabeleireira.

### Implementation for User Story 4

- [X] T020 [US4] Implementar `inativar(Long id)` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/service/ServicoService.java` validando a posse via `DomainOwnershipGuard.requireOwned(...)` e invocando `servico.inativar()` sobre `Servico.ativo` conforme `specs/004-crud-catalogo-servicos/data-model.md` sem exclusão física (depende de T016)
- [X] T021 [US4] Adicionar o endpoint `DELETE /servicos/{id}` retornando HTTP `204 No Content` em `backend/src/main/java/com/br/lfp/jujubas/catalogo/controller/ServicoController.java` conforme `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml` (depende de T017, T020)

### Tests for User Story 4

- [X] T022 [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoServiceTest.java` e `backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java` cobrindo `DELETE /servicos/{id}` (`204 No Content`, `ativo = false` sem `deleteById`, ocultação em `GET /servicos`, `?categoria=` e `?busca=`, `404` em operações repetidas sobre serviço inativo, `401` sem JWT e `404` anti-enumeração em tentativa cruzada entre Cabeleireira A e B) (depende de T019, T021)

**Checkpoint**: Todas as histórias de usuário (US1, US2, US3, US5 e US4) estão implementadas e verificadas de ponta a ponta.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Validação integral da suíte Maven, verificação de aderência ao contrato OpenAPI, auditoria de fronteira modular e execução dos critérios do `quickstart.md`.

- [X] T023 Executar a suíte completa `.\mvnw.cmd test` em `backend/` confirmando aprovação de 100% dos testes de `catalogo`, `cliente`, `auth` (incluindo `MultiTenantDomainIsolationTest`) e `domain` (`DomainEntitiesMappingTest`) sem regressões
- [X] T024 [P] Auditar a conformidade dos endpoints com `specs/004-crud-catalogo-servicos/contracts/servicos-api.yaml`, confirmar a preservação dos 5 módulos (`agenda`, `auth`, `catalogo`, `cliente`, `financeiro`) com `backend/src/main/java/com/br/lfp/jujubas/auth/` e `backend/src/main/java/com/br/lfp/jujubas/cliente/` inalterados e validar os cenários descritos em `specs/004-crud-catalogo-servicos/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — inicia imediatamente (`T001`, `T002`).
- **Foundational (Phase 2)**: Depende de `T001` — **BLOQUEIA** todas as histórias de usuário (`T003` a `T008`).
- **User Story 1 — Cadastro (Phase 3, P1 🎯 MVP)**: Depende de Phase 2 completa (`T003`–`T008`).
- **User Story 2 — Listagem e Filtros (Phase 4, P1)**: Depende de `T009` e `T010` (US1) por compartilhar `ServicoService`, `ServicoController` e as classes de teste em `catalogo/`.
- **User Story 3 — Detalhar e Atualizar (Phase 5, P1)**: Depende de `T009`, `T010` e `T015`.
- **User Story 5 — Segurança e Isolamento (Phase 6, P1)**: Depende de `T018` para consolidar a matriz completa de proteção e isolamento sobre todos os endpoints criados até a Phase 5.
- **User Story 4 — Inativação Lógica (Phase 7, P2)**: Depende de `T016`, `T017` e `T019`.
- **Polish (Phase 8)**: Depende de todas as fases anteriores concluídas (`T001`–`T022`).

### User Story Dependencies

- **US1 (P1)**: Independente após Phase 2 — entrega o incremento MVP (`POST /servicos`).
- **US2 (P1)**: Incrementa `ServicoService` e `ServicoController` iniciados na US1; testável de forma independente para listagem e filtros `?categoria=` e `?busca=`.
- **US3 (P1)**: Incrementa `ServicoService` e `ServicoController`; testável de forma independente para `GET/PUT /servicos/{id}`.
- **US5 (P1)**: Valida transversalmente autenticação stateless (`401`) e isolamento multi-cabeleireira (`404` anti-enumeração) sobre `POST`, `GET`, `GET /{id}` e `PUT /{id}`.
- **US4 (P2)**: Incrementa `ServicoService` e `ServicoController` com `DELETE /servicos/{id}`, incluindo seus próprios cenários de ocultação pós-inativação e isolamento cruzado.

### Within Each User Story

- Evolução de serviço (`ServicoService`) antes de exposição no controller (`ServicoController`).
- Controller implementado antes dos testes `@WebMvcTest` da respectiva operação.
- Validação de isolamento e de erros padronizados (`ApiErrorResponse`) concluída antes de avançar para a fase seguinte.

### Parallel Opportunities

- **Phase 1**: `T001` e `T002` podem executar em paralelo.
- **Phase 2**: `T005` e `T007` não dependem de `T003`; após `T003`, `T004`, `T006` e `T008` podem executar em paralelo.
- **Phase 3 (US1)**: `T011` (`ServicoServiceTest`) e `T012` (`ServicoControllerSecurityAndIsolationTest`) após `T010` podem ser escritos em paralelo por atuarem em arquivos distintos.
- **Phase 8**: `T024` pode ser executado em paralelo à análise final de resultados após `T023`.

---

## Parallel Examples

```text
# Phase 2 (após T003): tarefas paralelas em arquivos distintos
Task: "T004 [P] Estender ServicoRepository em backend/src/main/java/com/br/lfp/jujubas/catalogo/repository/ServicoRepository.java"
Task: "T005 [P] Criar ServicoRequest em backend/src/main/java/com/br/lfp/jujubas/catalogo/dto/ServicoRequest.java"
Task: "T006 [P] Criar ServicoResponse em backend/src/main/java/com/br/lfp/jujubas/catalogo/dto/ServicoResponse.java"
Task: "T007 [P] Criar ServicoExceptionHandler em backend/src/main/java/com/br/lfp/jujubas/catalogo/exception/ServicoExceptionHandler.java"
Task: "T008 [P] Criar ServicoEntityAndMigrationTest em backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoEntityAndMigrationTest.java"

# Phase 3 (US1, após T010): testes paralelos em arquivos distintos
Task: "T011 [P] [US1] Criar ServicoServiceTest em backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoServiceTest.java"
Task: "T012 [P] [US1] Criar ServicoControllerSecurityAndIsolationTest em backend/src/test/java/com/br/lfp/jujubas/catalogo/ServicoControllerSecurityAndIsolationTest.java"
```

---

## Implementation Strategy

### MVP First (Phase 1 + Phase 2 + User Story 1)

1. Concluir Phase 1 (`T001`–`T002`) para preparar a migration `V3` e verificar a fronteira modular.
2. Concluir Phase 2 (`T003`–`T008`) para consolidar `Servico`, `ServicoRepository`, DTOs e `ServicoExceptionHandler`.
3. Concluir Phase 3 (`T009`–`T012`) entregando `POST /servicos` com validações monetárias e atribuição segura de proprietária via JWT.
4. **STOP and VALIDATE**: Executar `.\mvnw.cmd test` em `backend/` validando `ServicoEntityAndMigrationTest`, `ServicoServiceTest` e `ServicoControllerSecurityAndIsolationTest`.

### Incremental Delivery

1. Setup + Foundational → base de dados, entidade e contratos DTO prontos.
2. US1 (`POST /servicos`) → MVP de cadastro de serviços validado e isolado.
3. US2 (`GET /servicos?categoria=&busca=`) → catálogo ordenado e seleção rápida para a Agenda.
4. US3 (`GET/PUT /servicos/{id}`) → consulta detalhada e atualização segura preservando atendimentos históricos.
5. US5 → matriz transversal de segurança JWT e isolamento multi-cabeleireira validada.
6. US4 (`DELETE /servicos/{id}`) → inativação lógica preservando histórico de atendimentos e faturamento 60/40.
7. Polish (`T023`–`T024`) → suíte completa verde e auditoria contra `quickstart.md` e `servicos-api.yaml`.

### Parallel Team Strategy

1. Equipe conclui Setup (`T001`–`T002`) e `Servico.java` (`T003`).
2. Na Phase 2, um desenvolvedor implementa `ServicoRepository` (`T004`) e `ServicoEntityAndMigrationTest` (`T008`), enquanto outro cria `ServicoRequest`, `ServicoResponse` e `ServicoExceptionHandler` (`T005`–`T007`).
3. Na sequência, um desenvolvedor conduz `ServicoService` + `ServicoController` incrementalmente (`US1` → `US2` → `US3` → `US4`) e outro mantém em paralelo a cobertura em `ServicoServiceTest` e `ServicoControllerSecurityAndIsolationTest` (`US1` → `US5` → `US4`).

---

## Notes

- `[P]` indica tarefas que alteram arquivos independentes sem dependência de tarefas em andamento.
- `[US1]`–`[US5]` garantem rastreabilidade direta com as histórias de usuário de `specs/004-crud-catalogo-servicos/spec.md`.
- Todos os artefatos de produção desta entrega permanecem estritamente confinados em `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`.
- Os quatro métodos originais de `ServicoRepository` criados no card `[S2-01]` devem ser mantidos para preservar a execução de `MultiTenantDomainIsolationTest`.
