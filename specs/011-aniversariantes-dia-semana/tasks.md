---
description: "Lista de tarefas executáveis para implementação do card [S4-02] — Consulta/Endpoint de Aniversariantes do Dia e da Semana com isolamento de domínio por cabeleireira"
---

# Tasks: Consulta de Aniversariantes do Dia e da Semana

**Input**: Design documents from `/specs/011-aniversariantes-dia-semana/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/aniversariantes-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `cliente` (`repository`, `service`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-013 e Definition of Done) e precedem a implementação nas histórias de usuário.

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

**Purpose**: Conferência das classes existentes nos módulos `cliente` e `auth` e auditoria das fronteiras do Monólito Modular e do schema Flyway antes da implementação de Aniversariantes.

- [X] T001 Verificar a aderência das classes existentes `backend/src/main/java/com/br/lfp/jujubas/cliente/entity/Cliente.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/controller/ClienteController.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/exception/ClienteExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/dto/ApiErrorResponse.java` às definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`Cliente.id`, `Cliente.usuario`, `Cliente.nome`, `Cliente.telefone`, `Cliente.dataNascimento`, `Cliente.ativo`, `Usuario.id`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/`, `backend/src/main/java/com/br/lfp/jujubas/agenda/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`, bem como as suítes existentes em `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Criação da exceção de validação de período, da projeção interna de repositório, do DTO público de saída e do enum de filtro compartilhados pelas histórias de usuário do módulo `cliente`, sem expor entidades JPA diretamente.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Criar a exceção `InvalidAniversariantePeriodoException` em `backend/src/main/java/com/br/lfp/jujubas/cliente/exception/InvalidAniversariantePeriodoException.java` conforme `specs/011-aniversariantes-dia-semana/research.md` (R2)
- [X] T004 [P] Criar o record de projeção `AniversarianteCandidato` em `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/AniversarianteCandidato.java` conforme as definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`AniversarianteCandidato.id`, `AniversarianteCandidato.nome`, `AniversarianteCandidato.telefone`, `AniversarianteCandidato.dataNascimento`) e `specs/011-aniversariantes-dia-semana/research.md` (R5)
- [X] T005 [P] Criar o record público `AniversarianteResponse` em `backend/src/main/java/com/br/lfp/jujubas/cliente/dto/AniversarianteResponse.java` conforme as definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`AniversarianteResponse.id`, `AniversarianteResponse.nome`, `AniversarianteResponse.telefone`, `AniversarianteResponse.dataNascimento`, `AniversarianteResponse.diaAniversario`, `AniversarianteResponse.aniversarioHoje`) e `specs/011-aniversariantes-dia-semana/research.md` (R4)
- [X] T006 Criar o enum `PeriodoAniversariante` com parsing validado `fromParam(String)` em `backend/src/main/java/com/br/lfp/jujubas/cliente/dto/PeriodoAniversariante.java` conforme as definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`PeriodoAniversariante.DIA`, `PeriodoAniversariante.SEMANA`) e `specs/011-aniversariantes-dia-semana/research.md` (R2) (depende de T003)

**Checkpoint**: Exceção, projeção interna, DTO público e enum de período prontos — as histórias de usuário podem iniciar.

---

## Phase 3: User Story 1 - Consulta de Aniversariantes do Dia no Painel Inicial (Priority: P1) 🎯 MVP

**Goal**: Expor `GET /clientes/aniversariantes` retornando clientes ativas próprias cujo dia e mês de nascimento coincidem com a data atual (ignorando o ano de nascimento), com default `DIA` quando `periodo` for omitido, `diaAniversario` (`dd/MM`), `aniversarioHoje = true`, ordenação determinística (`nome` case-insensitive ASC, `id` ASC) e retorno `200 OK` com `[]` quando não houver aniversariantes.

**Independent Test**: Executar `AniversarianteQueryContractTest`, `AniversarianteServiceTest` e `AniversarianteContractTest` cobrindo `DIA` e omissão de `periodo`, case-insensitivity de `"dia"`, desconsideração do ano de nascimento, precedência de `/clientes/aniversariantes` sobre `/clientes/{id}`, contrato JSON limpo do DTO, ordenação determinística e retorno `200 OK` com lista vazia `[]`.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US1**

- [X] T007 [P] [US1] Criar `AniversarianteQueryContractTest` em `backend/src/test/java/com/br/lfp/jujubas/cliente/repository/AniversarianteQueryContractTest.java` validando a anotação `@Query` de `findCandidatosAniversariantes` quanto à projeção `AniversarianteCandidato`, `EXTRACT(MONTH FROM c.dataNascimento)` e `EXTRACT(DAY FROM c.dataNascimento)` (depende de T004)
- [X] T008 [P] [US1] Criar `AniversarianteServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/cliente/service/AniversarianteServiceTest.java` utilizando `Clock.fixed` para validar `@Transactional(readOnly = true)`, visão `DIA` e default quando `periodo` é omitido, parsing case-insensitive de `"dia"`, desconsideração do ano de nascimento, formatação de `diaAniversario` (`dd/MM`), `aniversarioHoje = true`, desempate determinístico (`nome` case-insensitive ASC e `id` ASC) e lista vazia `[]` (depende de T004, T005, T006)
- [X] T009 [P] [US1] Criar `AniversarianteContractTest` (`@WebMvcTest(controllers = { AniversarianteController.class, ClienteController.class })`) em `backend/src/test/java/com/br/lfp/jujubas/cliente/controller/AniversarianteContractTest.java` validando precedência de `/clientes/aniversariantes` sobre `/clientes/{id}`, `200 OK` para `GET /clientes/aniversariantes` e `?periodo=DIA`, contrato JSON limpo (sem `usuario`, `usuarioId`, `ativo`, `observacoesGerais`) e `200 OK` com `[]` conforme `specs/011-aniversariantes-dia-semana/contracts/aniversariantes-api.yaml` (depende de T005, T006)

### Implementation for User Story 1

- [X] T010 [US1] Adicionar a query JPQL portável `findCandidatosAniversariantes(...)` em `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java` conforme as definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`Cliente.id`, `Cliente.usuario`, `Cliente.nome`, `Cliente.telefone`, `Cliente.dataNascimento`, `Cliente.ativo`, `AniversarianteCandidato.id`, `AniversarianteCandidato.nome`, `AniversarianteCandidato.telefone`, `AniversarianteCandidato.dataNascimento`) e `specs/011-aniversariantes-dia-semana/research.md` (R5) (depende de T004, T007)
- [X] T011 [US1] Implementar `AniversarianteService` (construtor público `@Autowired` delegando para construtor package-private com `Clock`; `@Transactional(readOnly = true)`) em `backend/src/main/java/com/br/lfp/jujubas/cliente/service/AniversarianteService.java` conforme as definições canônicas de `specs/011-aniversariantes-dia-semana/data-model.md` (`PeriodoAniversariante.DIA`, `PeriodoAniversariante.SEMANA`, `AniversarianteCandidato.id`, `AniversarianteCandidato.nome`, `AniversarianteCandidato.telefone`, `AniversarianteCandidato.dataNascimento`, `AniversarianteResponse.id`, `AniversarianteResponse.nome`, `AniversarianteResponse.telefone`, `AniversarianteResponse.dataNascimento`, `AniversarianteResponse.diaAniversario`, `AniversarianteResponse.aniversarioHoje`) e `specs/011-aniversariantes-dia-semana/research.md` (R2, R3, R5) (depende de T005, T006, T008, T010)
- [X] T012 [US1] Criar `AniversarianteController` (`@RestController`, `@RequestMapping("/clientes/aniversariantes")`, `@GetMapping`, `@Tag(name = "Clientes", ...)`, `@SecurityRequirement`, anotações OpenAPI `@Operation`/`@ApiResponses` para `200`, `400`, `401`, `403`) em `backend/src/main/java/com/br/lfp/jujubas/cliente/controller/AniversarianteController.java` e atualizar `backend/src/main/java/com/br/lfp/jujubas/cliente/exception/ClienteExceptionHandler.java` incluindo `AniversarianteController.class` em `assignableTypes` e `@ExceptionHandler(InvalidAniversariantePeriodoException.class)` retornando `400 Bad Request` (`ApiErrorResponse`) conforme `specs/011-aniversariantes-dia-semana/contracts/aniversariantes-api.yaml` e `specs/011-aniversariantes-dia-semana/research.md` (R1, R2) (depende de T003, T009, T011)

**Checkpoint**: User Story 1 (MVP) funcional e testada — `GET /clientes/aniversariantes` lista aniversariantes do dia com DTO limpo e sem conflito com `/clientes/{id}`.

---

## Phase 4: User Story 2 - Consulta de Aniversariantes da Semana Corrente e Virada de Período (Priority: P1)

**Goal**: Garantir suporte completo à visão semanal móvel (`SEMANA`, de `hoje` até `hoje + 6 dias`, inclusive) com tratamento exato de viradas de mês (28/29/30/31 dias), virada de ano (ordenando datas de dezembro antes de janeiro), segurança para `29/02` em anos bissextos e não bissextos, flag `aniversarioHoje` precisa e rejeição `400 Bad Request` para valores de `periodo` inválidos ou em branco.

**Independent Test**: Executar as expansões de `AniversarianteQueryContractTest`, `AniversarianteServiceTest` e `AniversarianteContractTest` validando a janela semanal, viradas de mês/ano, `29/02`, exclusão de `hoje - 1` e `hoje + 7`, `aniversarioHoje` (`true`/`false`), lista vazia `[]` e erro `400 Bad Request` padronizado sem stack trace para `periodo` inválido ou em branco.

### Tests for User Story 2

- [X] T013 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/repository/AniversarianteQueryContractTest.java` validando a ramificação de virada de mês/ano (`:cruzaMes = true`, `:mesFim`, `BETWEEN 1 AND :diaFim`) (depende de T010)
- [X] T014 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/service/AniversarianteServiceTest.java` com `Clock.fixed` cobrindo `SEMANA` (`hoje`..`hoje+6`, excluindo `hoje-1` e `hoje+7`), viradas de mês (28, 29, 30 e 31 dias), ordenação cronológica em virada de ano (`29/12..31/12` antes de `01/01..04/01`), `29/02` em ano bissexto e não bissexto, `aniversarioHoje` (`true` para hoje e `false` para `+1..+6`) e lançamento de `InvalidAniversariantePeriodoException` para `periodo` em branco ou inválido (depende de T011)
- [X] T015 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/controller/AniversarianteContractTest.java` cobrindo `GET /clientes/aniversariantes?periodo=SEMANA` (e `?periodo=semana` case-insensitive), `200 OK` com `[]` e `400 Bad Request` (`ApiErrorResponse`, sem campo `trace`) para `?periodo=MES`, `?periodo=INVALIDO` e `?periodo=` em branco conforme `specs/011-aniversariantes-dia-semana/contracts/aniversariantes-api.yaml` (depende de T012)

### Implementation for User Story 2

- [X] T016 [US2] Validar e refinar, se necessário, o cálculo dos parâmetros da janela semanal, a ordenação cronológica por offset de `MonthDay` em viradas de mês/ano, o tratamento seguro de `29/02` e a validação `400 Bad Request` em `backend/src/main/java/com/br/lfp/jujubas/cliente/service/AniversarianteService.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/dto/PeriodoAniversariante.java`, `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java` e `backend/src/main/java/com/br/lfp/jujubas/cliente/exception/ClienteExceptionHandler.java` conforme `specs/011-aniversariantes-dia-semana/data-model.md` (`PeriodoAniversariante.DIA`, `PeriodoAniversariante.SEMANA`, `Cliente.dataNascimento`, `AniversarianteResponse.diaAniversario`, `AniversarianteResponse.aniversarioHoje`) (depende de T013, T014, T015)

**Checkpoint**: Visão semanal com virada de mês/ano, `29/02` e validação `400` comprovadas.

---

## Phase 5: User Story 3 - Resiliência a Cadastros Incompletos, Clientes Inativas e Isolamento Estrito de Domínio (Priority: P1)

**Goal**: Comprovar que clientes sem `data_nascimento` são ignoradas silenciosamente sem gerar erro, que clientes inativadas logicamente são excluídas, que requisições sem JWT válido são bloqueadas com `401 Unauthorized` sem acessar o repositório, e que há isolamento estrito por cabeleireira (`usuario_id`) entre contas independentes.

**Independent Test**: Executar as expansões de `AniversarianteQueryContractTest`, `AniversarianteServiceTest` e `AniversarianteContractTest` com `SecurityConfig` e `JwtService` reais validando `dataNascimento == null`, `ativo = true`, tokens ausente/malformado/adulterado/expirado e isolamento completo entre Cabeleireira A e Cabeleireira B em `DIA` e `SEMANA`.

### Tests for User Story 3

- [X] T017 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/repository/AniversarianteQueryContractTest.java` verificando os filtros obrigatórios `c.usuario.id = :usuarioId`, `c.ativo = true` e `c.dataNascimento IS NOT NULL` conforme `specs/011-aniversariantes-dia-semana/data-model.md` (`Cliente.usuario`, `Cliente.ativo`, `Cliente.dataNascimento`, `Usuario.id`) (depende de T010)
- [X] T018 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/service/AniversarianteServiceTest.java` verificando descarte silencioso de `dataNascimento == null` (zero `NullPointerException`), resolução exclusiva via `AuthenticatedUserProvider.getCurrentUserId()` (Cabeleireira A vs Cabeleireira B) e lista vazia quando a profissional autenticada não possui aniversariantes (depende de T011)
- [X] T019 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/cliente/controller/AniversarianteContractTest.java` com `SecurityConfig` e `JwtService` reais cobrindo `401 Unauthorized` (`ApiErrorResponse`) para token ausente, malformado, adulterado e expirado (garantindo `verifyNoInteractions(clienteRepository)`) e isolamento multi-tenant estrito entre `tokenA` e `tokenB` nas visões `DIA` e `SEMANA` (incluindo B recebendo `200 OK` com `[]` enquanto A possui aniversariantes) conforme `specs/011-aniversariantes-dia-semana/contracts/aniversariantes-api.yaml` (depende de T012)

**Checkpoint**: Resiliência a dados nulos/inativos, segurança stateless (`401`) e isolamento estrito entre cabeleireiras comprovados em todas as camadas.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Atualização da collection Postman versionada, execução completa da suíte Maven, verificação de fronteiras modulares e auditoria final do diff conforme `quickstart.md`.

- [X] T020 [P] Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` ajustando `info.name`/`info.description` (22 endpoints) e adicionando a pasta `09 - Aniversariantes (Dia e Semana)` com 5 requisições (`DIA` `200 OK`, `SEMANA` `200 OK`, isolamento Cabeleireira B `200 OK`, período inválido `periodo=MES` `400 Bad Request` e sem header `Authorization` `401 Unauthorized`) reutilizando `{{baseUrl}}`, `{{tokenA}}` e `{{tokenB}}` sem credenciais hardcoded conforme `specs/011-aniversariantes-dia-semana/research.md` (R6) e `specs/011-aniversariantes-dia-semana/quickstart.md` (Cenário 4) (depende de T012)
- [X] T021 Executar `.\mvnw.cmd test` em `backend/` garantindo 100% de aprovação (novas suítes espelhadas `AniversarianteQueryContractTest`, `AniversarianteServiceTest` e `AniversarianteContractTest` + regressão completa de `auth/`, `cliente/`, `catalogo/` e `agenda/`), confirmar ausência de alterações fora do módulo `cliente` e da collection Postman (zero dependências circulares), validar o JSON de `backend/docs/postman/software-da-juju.postman_collection.json` sem credenciais hardcoded e auditar `git diff --stat` frente aos cenários de `specs/011-aniversariantes-dia-semana/quickstart.md` (depende de T016, T017, T018, T019, T020)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — iniciar imediatamente (`T001` ∥ `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` ∥ `T004` ∥ `T005`, e `T006` depende de `T003`).
- **User Story 1 (Phase 3 — P1 🎯 MVP)**: Depende de Phase 2 (`T007`, `T008`, `T009` em paralelo → `T010` → `T011` → `T012`).
- **User Story 2 (Phase 4 — P1)**: Depende de `T010`, `T011` e `T012` (`T013` ∥ `T014` ∥ `T015` → `T016`).
- **User Story 3 (Phase 5 — P1)**: Depende de `T010`, `T011` e `T012` (`T017` ∥ `T018` ∥ `T019`; pode rodar em paralelo com US2 agrupando por arquivo).
- **Polish (Phase 6)**: `T020` depende de `T012` (pode rodar em paralelo com US2/US3); `T021` depende de `T016`, `T017`, `T018`, `T019` e `T020`.

### User Story Dependencies

- **User Story 1 (P1)**: Independente após Phase 2 (MVP funcional e testável isoladamente).
- **User Story 2 (P1)**: Comprova e refina a janela semanal móvel, viradas de mês/ano, `29/02` e erro `400` sobre os artefatos entregues em US1.
- **User Story 3 (P1)**: Comprova resiliência a `data_nascimento` nula, exclusão de inativas, segurança stateless (`401`) e isolamento multi-tenant sobre query, serviço e controller entregues em US1.

### Parallel Opportunities

- **Setup**: `T001` ∥ `T002`
- **Foundational**: `T003` ∥ `T004` ∥ `T005` (seguidos por `T006`)
- **US1 (Tests)**: `T007` ∥ `T008` ∥ `T009`
- **US2, US3 e Postman**: `T013`/`T017` (`AniversarianteQueryContractTest.java`) ∥ `T014`/`T018` (`AniversarianteServiceTest.java`) ∥ `T015`/`T019` (`AniversarianteContractTest.java`) ∥ `T020` (`software-da-juju.postman_collection.json`)

---

## Parallel Example: User Story 1, User Story 2 & User Story 3

```text
# Foundational em paralelo (arquivos distintos):
T003 -> backend/src/main/java/com/br/lfp/jujubas/cliente/exception/InvalidAniversariantePeriodoException.java
T004 -> backend/src/main/java/com/br/lfp/jujubas/cliente/repository/AniversarianteCandidato.java
T005 -> backend/src/main/java/com/br/lfp/jujubas/cliente/dto/AniversarianteResponse.java

# Escrever testes de US1 em paralelo (arquivos distintos):
T007 -> backend/src/test/java/com/br/lfp/jujubas/cliente/repository/AniversarianteQueryContractTest.java
T008 -> backend/src/test/java/com/br/lfp/jujubas/cliente/service/AniversarianteServiceTest.java
T009 -> backend/src/test/java/com/br/lfp/jujubas/cliente/controller/AniversarianteContractTest.java

# Após T012, expandir testes de US2/US3 e atualizar Postman em frentes paralelas (agrupando por arquivo):
T013 + T017 -> AniversarianteQueryContractTest.java
T014 + T018 -> AniversarianteServiceTest.java
T015 + T019 -> AniversarianteContractTest.java
T020        -> backend/docs/postman/software-da-juju.postman_collection.json
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. Concluir Phase 1 (Setup: `T001`–`T002`) e Phase 2 (Foundational: `T003`–`T006`).
2. Concluir Phase 3 (User Story 1: `T007`–`T012` — `GET /clientes/aniversariantes` visão `DIA` e default).
3. Validar independentemente as suítes `AniversarianteQueryContractTest`, `AniversarianteServiceTest` e `AniversarianteContractTest`.

### Incremental Delivery

1. Setup + Foundational → exceção, projeção `AniversarianteCandidato`, DTO `AniversarianteResponse` e enum `PeriodoAniversariante` prontos.
2. US1 → endpoint `GET /clientes/aniversariantes` funcional na visão diária (MVP).
3. US2 → visão semanal móvel (`SEMANA`), viradas de mês/ano em ordem cronológica real, `29/02` seguro e validação `400`.
4. US3 → descarte silencioso de `data_nascimento` nula, exclusão de inativas, segurança JWT (`401`) e isolamento estrito entre cabeleireiras.
5. Polish (`T020`–`T021`) → collection Postman atualizada (`09 - Aniversariantes`), regressão completa `.\mvnw.cmd test`, verificação de fronteiras modulares e auditoria final do diff.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependências pendentes.
- Nenhuma nova migration Flyway nem nova dependência em `backend/pom.xml` é necessária.
- Todas as alterações de código Java e testes permanecem estritamente encapsuladas no módulo `cliente` (`src/main` e `src/test`), mantendo `auth`, `catalogo`, `agenda` e `financeiro` inalterados e sem dependências circulares.
- A collection Postman (`backend/docs/postman/software-da-juju.postman_collection.json`) deve reutilizar exclusivamente variáveis existentes (`{{baseUrl}}`, `{{tokenA}}`, `{{tokenB}}`) sem credenciais hardcoded.
- **Resultado da execução `.\mvnw.cmd test` (2026-12-24)**: `181/182` testes passaram (`AniversarianteQueryContractTest` 3/3, `AniversarianteServiceTest` 14/14, `AniversarianteContractTest` 5/5 e todas as suítes de `auth`, `cliente`, `catalogo`, `agenda` e `domain` sem falhas). O único erro foi `JujubasApplicationTests.contextLoads` por credencial externa do PostgreSQL local (`FATAL: password authentication failed for user "navadmin"`), não relacionado às alterações deste card.
