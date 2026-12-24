---
description: "Lista de tarefas executáveis para implementação do card [S4-01] — Consulta/Endpoint de Retornos Pendentes (Alertas de Recorrência) com isolamento de domínio por cabeleireira"
---

# Tasks: Consulta de Retornos Pendentes (Alertas de Recorrência)

**Input**: Design documents from `/specs/010-retornos-pendentes-recorrencia/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/retornos-pendentes-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `agenda` (`repository`, `service`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-013 e Definition of Done) e precedem a implementação nas histórias de usuário.

**Organization**: As tarefas estão agrupadas por história de usuário (`US1` a `US3`, todas com prioridade `P1` em `spec.md`) para permitir implementação, teste e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`
- **Collection Postman**: `backend/docs/postman/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência das classes existentes nos módulos `agenda`, `catalogo`, `cliente` e `auth` e auditoria das fronteiras do Monólito Modular e do schema Flyway antes da implementação de Retornos Pendentes.

- [X] T001 Verificar a aderência das classes existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/ItemAtendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/entity/Servico.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/entity/Cliente.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` às definições canônicas de `specs/010-retornos-pendentes-recorrencia/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `Servico.id`, `Servico.usuario`, `Servico.categoria`, `Servico.nomeVariacao`, `Servico.diasRecorrencia`, `Cliente.id`, `Cliente.usuario`, `Cliente.nome`, `Cliente.telefone`, `Cliente.ativo`, `Usuario.id`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`, bem como as suítes existentes em `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Criação da projeção interna de repositório e do DTO público de saída compartilhados pelas histórias de usuário do módulo `agenda`, sem expor entidades JPA diretamente.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Criar o record de projeção `RetornoPendenteCandidato` em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteCandidato.java` conforme as definições canônicas de `specs/010-retornos-pendentes-recorrencia/data-model.md` (`RetornoPendenteCandidato.clienteId`, `RetornoPendenteCandidato.nome`, `RetornoPendenteCandidato.telefone`, `RetornoPendenteCandidato.servicoId`, `RetornoPendenteCandidato.categoria`, `RetornoPendenteCandidato.nomeVariacao`, `RetornoPendenteCandidato.diasRecorrencia`, `RetornoPendenteCandidato.atendimentoId`, `RetornoPendenteCandidato.dataHora`) e `specs/010-retornos-pendentes-recorrencia/research.md` (R4)
- [X] T004 [P] Criar o record público `RetornoPendenteResponse` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/RetornoPendenteResponse.java` conforme as definições canônicas de `specs/010-retornos-pendentes-recorrencia/data-model.md` (`RetornoPendenteResponse.clienteId`, `RetornoPendenteResponse.nome`, `RetornoPendenteResponse.telefone`, `RetornoPendenteResponse.servicoId`, `RetornoPendenteResponse.categoria`, `RetornoPendenteResponse.nomeVariacao`, `RetornoPendenteResponse.diasRecorrencia`, `RetornoPendenteResponse.dataUltimoAtendimento`, `RetornoPendenteResponse.dataPrevistaRetorno`, `RetornoPendenteResponse.diasEmAtraso`) e `specs/010-retornos-pendentes-recorrencia/research.md` (R3)

**Checkpoint**: Projeção interna e DTO público prontos — as histórias de usuário podem iniciar.

---

## Phase 3: User Story 1 - Identificação e Priorização de Clientes com Retorno Pendente no Painel Inicial (Priority: P1) 🎯 MVP

**Goal**: Expor `GET /retornos-pendentes` retornando clientes ativas próprias cujo último atendimento `CONCLUIDO` de um serviço com `diasRecorrencia > 0` atingiu ou ultrapassou o prazo de retorno (`dataUltimoAtendimento + diasRecorrencia <= hoje`), ordenado do retorno mais atrasado para o mais recente (com desempate determinístico) e retornando `200 OK` com `[]` quando não houver pendências.

**Independent Test**: Executar `RetornoPendenteQueryContractTest`, `RetornoPendenteServiceTest` e `RetornoPendenteContractTest` cobrindo clientes atrasadas, vencendo exatamente hoje (`diasEmAtraso = 0`), ainda dentro do prazo (excluídas), ordenação decrescente por atraso com desempate, completude do DTO e retorno `200 OK` com lista vazia `[]`.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US1**

- [X] T005 [P] [US1] Criar `RetornoPendenteQueryContractTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteQueryContractTest.java` validando a anotação `@Query` de `findCandidatosRetornoPendente` quanto à projeção `RetornoPendenteCandidato`, `a.status = :statusConcluido`, `s.diasRecorrencia IS NOT NULL`, `s.diasRecorrencia > 0`, `c.ativo = true` e `ORDER BY a.dataHora DESC, a.id DESC` (depende de T003)
- [X] T006 [P] [US1] Criar `RetornoPendenteServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteServiceTest.java` utilizando `Clock.fixed` para validar `@Transactional(readOnly = true)`, cálculo de `dataPrevistaRetorno` e `diasEmAtraso`, fronteira de vencimento hoje (`diasEmAtraso = 0`), exclusão de prazo futuro (`> hoje`), ordenação por `diasEmAtraso` DESC com desempates (`nome` case-insensitive ASC e `clienteId` ASC) e retorno de lista vazia `[]` (depende de T003, T004)
- [X] T007 [P] [US1] Criar `RetornoPendenteContractTest` (`@WebMvcTest(controllers = RetornoPendenteController.class)`) em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/RetornoPendenteContractTest.java` cobrindo `GET /retornos-pendentes` (`200 OK` com lista populada ordenada contendo todos os campos do DTO sem vazamento de entidades JPA e `200 OK` com `[]`) conforme `specs/010-retornos-pendentes-recorrencia/contracts/retornos-pendentes-api.yaml` (depende de T003, T004)

### Implementation for User Story 1

- [X] T008 [US1] Adicionar a query JPQL consolidada `findCandidatosRetornoPendente(Long usuarioId, StatusAtendimento statusConcluido, StatusAtendimento statusAgendado, LocalDateTime inicioDeHoje)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme as definições canônicas de `specs/010-retornos-pendentes-recorrencia/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `Servico.id`, `Servico.usuario`, `Servico.categoria`, `Servico.nomeVariacao`, `Servico.diasRecorrencia`, `Cliente.id`, `Cliente.usuario`, `Cliente.nome`, `Cliente.telefone`, `Cliente.ativo`, `RetornoPendenteCandidato.clienteId`, `RetornoPendenteCandidato.nome`, `RetornoPendenteCandidato.telefone`, `RetornoPendenteCandidato.servicoId`, `RetornoPendenteCandidato.categoria`, `RetornoPendenteCandidato.nomeVariacao`, `RetornoPendenteCandidato.diasRecorrencia`, `RetornoPendenteCandidato.atendimentoId`, `RetornoPendenteCandidato.dataHora`) e `specs/010-retornos-pendentes-recorrencia/research.md` (R4) (depende de T003, T005)
- [X] T009 [US1] Implementar `RetornoPendenteService` (construtor público `@Autowired` delegando para construtor package-private com `Clock`; `@Transactional(readOnly = true) public List<RetornoPendenteResponse> listarRetornosPendentes()`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteService.java` conforme as definições canônicas de `specs/010-retornos-pendentes-recorrencia/data-model.md` (`RetornoPendenteCandidato.clienteId`, `RetornoPendenteCandidato.nome`, `RetornoPendenteCandidato.telefone`, `RetornoPendenteCandidato.servicoId`, `RetornoPendenteCandidato.categoria`, `RetornoPendenteCandidato.nomeVariacao`, `RetornoPendenteCandidato.diasRecorrencia`, `RetornoPendenteCandidato.atendimentoId`, `RetornoPendenteCandidato.dataHora`, `RetornoPendenteResponse.clienteId`, `RetornoPendenteResponse.nome`, `RetornoPendenteResponse.telefone`, `RetornoPendenteResponse.servicoId`, `RetornoPendenteResponse.categoria`, `RetornoPendenteResponse.nomeVariacao`, `RetornoPendenteResponse.diasRecorrencia`, `RetornoPendenteResponse.dataUltimoAtendimento`, `RetornoPendenteResponse.dataPrevistaRetorno`, `RetornoPendenteResponse.diasEmAtraso`) e `specs/010-retornos-pendentes-recorrencia/research.md` (R2, R4) (depende de T004, T006, T008)
- [X] T010 [US1] Criar `RetornoPendenteController` (`@RestController`, `@RequestMapping("/retornos-pendentes")`, `@GetMapping`, `@SecurityRequirement`, anotações OpenAPI `@Operation`/`@ApiResponses` para `200`, `401`, `403`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/RetornoPendenteController.java` e incluir `RetornoPendenteController.class` em `assignableTypes` de `backend/src/main/java/com/br/lfp/jujubas/agenda/exception/AtendimentoExceptionHandler.java` conforme `specs/010-retornos-pendentes-recorrencia/contracts/retornos-pendentes-api.yaml` e `specs/010-retornos-pendentes-recorrencia/research.md` (R1) (depende de T007, T009)

**Checkpoint**: User Story 1 (MVP) funcional e testada — `GET /retornos-pendentes` identifica e prioriza clientes com retorno pendente.

---

## Phase 4: User Story 2 - Exclusão de Falsos Positivos e Consolidação de Elegibilidade por Cliente (Priority: P1)

**Goal**: Garantir precisão absoluta nos alertas: excluir clientes com agendamento futuro (`AGENDADO` com `dataHora >= inicioDeHoje`), ignorar atendimentos `AGENDADO`/`CANCELADO`, clientes inativadas e serviços sem recorrência, manter histórico de serviços recorrentes mesmo se inativados no catálogo, sobrescrever conclusões antigas pela repetição mais recente do mesmo serviço e consolidar no máximo 1 alerta por cliente escolhendo o serviço mais urgente com desempate determinístico.

**Independent Test**: Executar as expansões de `RetornoPendenteQueryContractTest` e `RetornoPendenteServiceTest` validando a subconsulta `NOT EXISTS`, filtros de elegibilidade, deduplicação por `(clienteId, servicoId)` e consolidação sem duplicatas por cliente com desempates determinísticos.

### Tests for User Story 2

- [X] T011 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteQueryContractTest.java` validando a subconsulta `NOT EXISTS` de supressão por agendamento futuro (`futuro.cliente.id = c.id`, `futuro.status = :statusAgendado`, `futuro.dataHora >= :inicioDeHoje`), filtro `c.ativo = true`, filtro exclusivo `a.status = :statusConcluido`, recorrência positiva (`s.diasRecorrencia IS NOT NULL`, `s.diasRecorrencia > 0`) e ausência de filtro em `s.ativo` (depende de T008)
- [X] T012 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteServiceTest.java` cobrindo deduplicação de `(clienteId, servicoId)` (repetição recente dentro do prazo substituindo conclusão antiga vencida e duas conclusões vencidas mantendo a mais recente), consolidação por cliente (no máximo 1 alerta por `clienteId` priorizando `dataPrevistaRetorno` ASC, `dataUltimoAtendimento` DESC e `servicoId` ASC) e verificação de que `inicioDeHoje = LocalDate.now(clock).atStartOfDay()` é repassado à query para suprimir agendamentos a partir de hoje sem ocultar `AGENDADO` antigos abandonados (depende de T009)

### Implementation for User Story 2

- [X] T013 [US2] Validar e refinar, se necessário, a deduplicação por `(clienteId, servicoId)` e a consolidação por cliente com desempate determinístico em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteService.java` e a subconsulta `NOT EXISTS` de agendamentos futuros em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme `specs/010-retornos-pendentes-recorrencia/data-model.md` (`Atendimento.status`, `Atendimento.dataHora`, `Cliente.ativo`, `Servico.diasRecorrencia`, `RetornoPendenteResponse.clienteId`, `RetornoPendenteResponse.servicoId`, `RetornoPendenteResponse.dataUltimoAtendimento`, `RetornoPendenteResponse.dataPrevistaRetorno`, `RetornoPendenteResponse.diasEmAtraso`) (depende de T011, T012)

**Checkpoint**: Zero falsos positivos e consolidação determinística de no máximo 1 alerta por cliente comprovados.

---

## Phase 5: User Story 3 - Isolamento Estrito de Domínio e Segurança na Consulta de Retornos Pendentes (Priority: P1)

**Goal**: Comprovar que `GET /retornos-pendentes` exige autenticação JWT válida (`401 Unauthorized` com `ApiErrorResponse` e zero consultas ao repositório), resolve a profissional exclusivamente via `AuthenticatedUserProvider` e aplica defesa em profundidade (`usuario.id = :usuarioId` em atendimento, cliente, serviço e subconsulta `NOT EXISTS`) impedindo qualquer vazamento ou interferência entre cabeleireiras.

**Independent Test**: Executar as expansões de `RetornoPendenteQueryContractTest`, `RetornoPendenteServiceTest` e `RetornoPendenteContractTest` com `SecurityConfig` e `JwtService` reais validando tokens ausente/malformado/adulterado/expirado e isolamento completo entre Cabeleireira A e Cabeleireira B.

### Tests for User Story 3

- [X] T014 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteQueryContractTest.java` verificando os 4 filtros explícitos de isolamento multi-tenant (`a.usuario.id = :usuarioId`, `c.usuario.id = :usuarioId`, `s.usuario.id = :usuarioId` e `futuro.usuario.id = :usuarioId`) conforme `specs/010-retornos-pendentes-recorrencia/data-model.md` (`Atendimento.usuario`, `Cliente.usuario`, `Servico.usuario`, `Usuario.id`) (depende de T008)
- [X] T015 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteServiceTest.java` validando resolução exclusiva de `AuthenticatedUserProvider.getCurrentUserId()` para Cabeleireira A vs Cabeleireira B e retorno de lista vazia `[]` quando a profissional autenticada não possui pendências (depende de T009)
- [X] T016 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/RetornoPendenteContractTest.java` com `SecurityConfig` e `JwtService` reais cobrindo `401 Unauthorized` com `ApiErrorResponse` (token ausente, malformado, adulterado e expirado, garantindo `verifyNoInteractions(atendimentoRepository)`) e isolamento multi-tenant entre tokens da Cabeleireira A e da Cabeleireira B (incluindo B recebendo `200 OK` com `[]` enquanto A possui alertas pendentes) conforme `specs/010-retornos-pendentes-recorrencia/contracts/retornos-pendentes-api.yaml` (depende de T010)

**Checkpoint**: Segurança stateless e isolamento estrito entre cabeleireiras comprovados em todas as camadas.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Atualização da collection Postman versionada, execução completa da suíte Maven, verificação de ausência de dependências circulares e auditoria final do diff conforme `quickstart.md`.

- [X] T017 [P] Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` ajustando `info.name`/`info.description` e adicionando a pasta `08 - Retornos Pendentes (Alertas de Recorrência)` reutilizando `{{baseUrl}}`, `{{tokenA}}`/`{{token}}` e `{{tokenB}}` sem credenciais hardcoded (sucesso autenticado Cabeleireira A `200 OK`, isolamento Cabeleireira B `200 OK`, ausência de token `401` e token inválido `401`) conforme `specs/010-retornos-pendentes-recorrencia/research.md` (R6) e `specs/010-retornos-pendentes-recorrencia/quickstart.md` (Cenário 4) (depende de T010)
- [X] T018 Executar `.\mvnw.cmd test` em `backend/` garantindo 100% de aprovação (novas suítes espelhadas `RetornoPendenteQueryContractTest`, `RetornoPendenteServiceTest` e `RetornoPendenteContractTest` + regressão completa de `auth/`, `cliente/`, `catalogo/` e `agenda/`), confirmar zero imports de `agenda` em `backend/src/main/java/com/br/lfp/jujubas/cliente/` e `backend/src/main/java/com/br/lfp/jujubas/catalogo/`, validar JSON e ausência de credenciais hardcoded em `backend/docs/postman/software-da-juju.postman_collection.json` e auditar `git diff --stat` frente aos cenários de `specs/010-retornos-pendentes-recorrencia/quickstart.md` (depende de T013, T014, T015, T016, T017)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — iniciar imediatamente (`T001` ∥ `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` ∥ `T004`).
- **User Story 1 (Phase 3 — P1 🎯 MVP)**: Depende de Phase 2 (`T005`, `T006`, `T007` em paralelo → `T008` → `T009` → `T010`).
- **User Story 2 (Phase 4 — P1)**: Depende de `T008` e `T009` (`T011` ∥ `T012` → `T013`).
- **User Story 3 (Phase 5 — P1)**: Depende de `T008`, `T009` e `T010` (`T014` ∥ `T015` ∥ `T016`; pode rodar em paralelo com US2).
- **Polish (Phase 6)**: `T017` depende de `T010` (pode rodar em paralelo com US2/US3); `T018` depende de `T013`, `T014`, `T015`, `T016` e `T017`.

### User Story Dependencies

- **User Story 1 (P1)**: Independente após Phase 2 (MVP funcional e testável isoladamente).
- **User Story 2 (P1)**: Comprova e refina a precisão de exclusão e consolidação sobre a query e serviço entregues em US1.
- **User Story 3 (P1)**: Comprova segurança stateless (`401`) e isolamento multi-tenant em profundidade sobre query, serviço e controller entregues em US1.

### Parallel Opportunities

- **Setup**: `T001` ∥ `T002`
- **Foundational**: `T003` ∥ `T004`
- **US1 (Tests)**: `T005` ∥ `T006` ∥ `T007`
- **US2, US3 e Postman**: `T011` ∥ `T012` ∥ `T014` ∥ `T015` ∥ `T016` ∥ `T017` (nota: ao editar o mesmo arquivo de teste em paralelo, agrupar por arquivo: `RetornoPendenteQueryContractTest`, `RetornoPendenteServiceTest` e `RetornoPendenteContractTest`)

---

## Parallel Example: User Story 1, User Story 2 & User Story 3

```text
# Foundational em paralelo (arquivos distintos):
T003 -> backend/src/main/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteCandidato.java
T004 -> backend/src/main/java/com/br/lfp/jujubas/agenda/dto/RetornoPendenteResponse.java

# Escrever testes de US1 em paralelo (arquivos distintos):
T005 -> backend/src/test/java/com/br/lfp/jujubas/agenda/repository/RetornoPendenteQueryContractTest.java
T006 -> backend/src/test/java/com/br/lfp/jujubas/agenda/service/RetornoPendenteServiceTest.java
T007 -> backend/src/test/java/com/br/lfp/jujubas/agenda/controller/RetornoPendenteContractTest.java

# Após T010, validar US2, US3 e Postman em frentes paralelas (arquivos distintos):
T011 + T014 -> RetornoPendenteQueryContractTest.java
T012 + T015 -> RetornoPendenteServiceTest.java
T016        -> RetornoPendenteContractTest.java
T017        -> backend/docs/postman/software-da-juju.postman_collection.json
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Concluir Phase 1 (Setup: `T001`–`T002`) e Phase 2 (Foundational: `T003`–`T004`).
2. Concluir Phase 3 (User Story 1: `T005`–`T010` — `GET /retornos-pendentes`).
3. Validar independentemente as suítes `RetornoPendenteQueryContractTest`, `RetornoPendenteServiceTest` e `RetornoPendenteContractTest`.

### Incremental Delivery

1. Setup + Foundational → projeção `RetornoPendenteCandidato` e DTO `RetornoPendenteResponse` prontos.
2. US1 → endpoint `GET /retornos-pendentes` funcional e ordenado por atraso (MVP).
3. US2 → exclusão de falsos positivos (`NOT EXISTS` agendamento futuro, `CONCLUIDO`, `diasRecorrencia > 0`, `c.ativo = true`) e consolidação sem duplicatas por cliente.
4. US3 → segurança JWT (`401`) e isolamento estrito multi-tenant em profundidade comprovados.
5. Polish (`T017`–`T018`) → collection Postman atualizada (`08 - Retornos Pendentes`), regressão completa `.\mvnw.cmd test`, verificação de zero dependências circulares e auditoria final do diff.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependências pendentes.
- Nenhuma nova migration Flyway nem nova dependência em `backend/pom.xml` é necessária.
- Todas as alterações de código Java e testes permanecem estritamente encapsuladas no módulo `agenda` (`src/main` e `src/test`), mantendo `auth`, `cliente`, `catalogo` e `financeiro` inalterados e sem dependências circulares.
- A collection Postman (`backend/docs/postman/software-da-juju.postman_collection.json`) deve reutilizar exclusivamente variáveis existentes (`{{baseUrl}}`, `{{tokenA}}`/`{{token}}`, `{{tokenB}}`) sem credenciais hardcoded.
