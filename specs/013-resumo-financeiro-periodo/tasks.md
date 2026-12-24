---
description: "Lista de tarefas executáveis para implementação do card [S4-04] — Endpoint de Resumo Financeiro (60% Salão / 40% Profissional e Abatimento de Despesas) no módulo financeiro com isolamento de domínio por cabeleireira"
---

# Tasks: Resumo Financeiro por Período com Divisão 60/40 e Abatimento de Despesas

**Input**: Design documents from `/specs/013-resumo-financeiro-periodo/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/resumo-financeiro-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `financeiro` (`repository`, `service`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-014 e Definition of Done) e precedem a implementação nas histórias de usuário.

**Organization**: As tarefas estão agrupadas por história de usuário (`US1` a `US4`) para permitir implementação, teste e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Migrations e recursos**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`
- **Collection Postman**: `backend/docs/postman/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência das classes existentes nos módulos `agenda`, `financeiro` e `auth` e auditoria das fronteiras do Monólito Modular e do schema Flyway antes da implementação do resumo financeiro.

- [X] T001 Verificar a aderência das classes existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/StatusAtendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/entity/Despesa.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/exception/GlobalSecurityExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/dto/ApiErrorResponse.java` e `backend/src/main/java/com/br/lfp/jujubas/auth/security/OpenApiConfig.java` às definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`Atendimento.usuario`, `Atendimento.status`, `Atendimento.dataHora`, `Atendimento.valorTotal`, `Despesa.usuario`, `Despesa.data`, `Despesa.valor`, `Usuario.id`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/entity/Despesa.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/DespesaService.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/DespesaController.java`, `backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/DespesaExceptionHandler.java`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e as suítes existentes em `backend/src/test/java/com/br/lfp/jujubas/` (`DomainEntitiesMappingTest`, `MultiTenantDomainIsolationTest` e `Despesa*Test`)

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Criação da projeção agregada de leitura em `agenda.repository`, do DTO de resposta e da exceção de filtro inválido em `financeiro`, garantindo desacoplamento total das entidades JPA e DAG acíclico (`financeiro -> {auth, agenda}`).

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 [P] Criar o record de projeção `FaturamentoConcluidoResumo` em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/FaturamentoConcluidoResumo.java` conforme as definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`FaturamentoConcluidoResumo.quantidadeAtendimentosConcluidos`, `FaturamentoConcluidoResumo.faturamentoBruto`) e `specs/013-resumo-financeiro-periodo/research.md` (R1, R4)
- [X] T004 [P] Criar o record DTO de saída `ResumoFinanceiroResponse` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/ResumoFinanceiroResponse.java` conforme as definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`ResumoFinanceiroResponse.dataInicio`, `ResumoFinanceiroResponse.dataFim`, `ResumoFinanceiroResponse.quantidadeAtendimentosConcluidos`, `ResumoFinanceiroResponse.faturamentoBruto`, `ResumoFinanceiroResponse.valorSalao`, `ResumoFinanceiroResponse.valorProfissional`, `ResumoFinanceiroResponse.totalDespesas`, `ResumoFinanceiroResponse.saldoLiquido`)
- [X] T005 [P] Criar a exceção `InvalidResumoFinanceiroFilterException` em `backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/InvalidResumoFinanceiroFilterException.java` conforme `specs/013-resumo-financeiro-periodo/data-model.md` e `specs/013-resumo-financeiro-periodo/research.md` (R2, R5)

**Checkpoint**: Projeção, DTO de saída e exceção dedicados prontos — as histórias de usuário podem iniciar.

---

## Phase 3: User Story 1 - Consulta do Resumo Financeiro por Período com Divisão 60/40 e Abatimento de Despesas (Priority: P1) 🎯 MVP

**Goal**: Expor `GET /financeiro/resumo?dataInicio=...&dataFim=...` consolidando quantidade de atendimentos `CONCLUIDO`, `faturamentoBruto`, divisão `valorSalao` (60%) / `valorProfissional` (40%), `totalDespesas` e `saldoLiquido` (`valorSalao - totalDespesas`), 100% em `BigDecimal` com `RoundingMode.HALF_UP` e escala 2, sem expor entidades JPA.

**Independent Test**: Executar `ResumoFinanceiroQueryContractTest`, `ResumoFinanceiroServiceTest` e `ResumoFinanceiroControllerSecurityAndIsolationTest` validando o cálculo exato em período informado (cenário normal e arredondamentos `HALF_UP` para `0.01`, `100.01`, `100.02` e `33.35`), garantindo `valorSalao + valorProfissional == faturamentoBruto`, `saldoLiquido == valorSalao - totalDespesas` e contrato JSON `200 OK` conforme `contracts/resumo-financeiro-api.yaml`.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e garantir que falhem antes da implementação de US1**

- [X] T006 [P] [US1] Criar `ResumoFinanceiroQueryContractTest` em `backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/ResumoFinanceiroQueryContractTest.java` validando via reflexão as `@Query` JPQL de `AtendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo` e `DespesaRepository.sumValorByUsuarioIdAndPeriodo`, o construtor boxed de `FaturamentoConcluidoResumo` (`Long`, `BigDecimal`) e a preservação de todos os métodos existentes nos dois repositórios conforme `specs/013-resumo-financeiro-periodo/data-model.md` (depende de T001, T003)
- [X] T007 [P] [US1] Criar `ResumoFinanceiroServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroServiceTest.java` cobrindo `consultarResumo(LocalDate, LocalDate)` em período explícito válido com `BigDecimal` (cenário normal e arredondamento `RoundingMode.HALF_UP` para `0.01`, `100.01`, `100.02` e `33.35`, verificando `valorSalao + valorProfissional == faturamentoBruto` e `saldoLiquido == valorSalao - totalDespesas`) (depende de T003, T004)
- [X] T008 [P] [US1] Criar `ResumoFinanceiroControllerSecurityAndIsolationTest` (`@WebMvcTest(controllers = ResumoFinanceiroController.class)`) em `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java` cobrindo `GET /financeiro/resumo?dataInicio=...&dataFim=...` (`200 OK`, contrato JSON completo de `ResumoFinanceiroResponse` sem expor entidades nem `usuario`/`usuarioId`) conforme `specs/013-resumo-financeiro-periodo/contracts/resumo-financeiro-api.yaml` (depende de T004, T005)

### Implementation for User Story 1

- [X] T009 [P] [US1] Adicionar a query JPQL agregada `summarizeConcluidosByUsuarioIdAndPeriodo` (preservando todos os métodos existentes) em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme as definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`Atendimento.usuario`, `Atendimento.status`, `Atendimento.dataHora`, `Atendimento.valorTotal`, `FaturamentoConcluidoResumo.quantidadeAtendimentosConcluidos`, `FaturamentoConcluidoResumo.faturamentoBruto`, `Usuario.id`) e `specs/013-resumo-financeiro-periodo/research.md` (R4) (depende de T003, T006)
- [X] T010 [P] [US1] Adicionar a query JPQL agregada `sumValorByUsuarioIdAndPeriodo` (preservando os 12 métodos existentes) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java` conforme as definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`Despesa.usuario`, `Despesa.data`, `Despesa.valor`, `Usuario.id`) e `specs/013-resumo-financeiro-periodo/research.md` (R4) (depende de T006)
- [X] T011 [US1] Criar `ResumoFinanceiroService` (`@Service`, `@Transactional(readOnly = true)`, construtor `@Autowired` e construtor package-private com `Clock`) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroService.java` implementando `consultarResumo(LocalDate dataInicio, LocalDate dataFim)` com aritmética 100% `BigDecimal` (`RoundingMode.HALF_UP`, escala `2`), resolução do mês civil corrente quando ambas as datas são omitidas, validação de intervalo/período incompleto e normalização defensiva de `null` para `0.00` conforme as definições canônicas de `specs/013-resumo-financeiro-periodo/data-model.md` (`ResumoFinanceiroResponse.dataInicio`, `ResumoFinanceiroResponse.dataFim`, `ResumoFinanceiroResponse.quantidadeAtendimentosConcluidos`, `ResumoFinanceiroResponse.faturamentoBruto`, `ResumoFinanceiroResponse.valorSalao`, `ResumoFinanceiroResponse.valorProfissional`, `ResumoFinanceiroResponse.totalDespesas`, `ResumoFinanceiroResponse.saldoLiquido`, `FaturamentoConcluidoResumo.quantidadeAtendimentosConcluidos`, `FaturamentoConcluidoResumo.faturamentoBruto`) e `specs/013-resumo-financeiro-periodo/research.md` (R2, R3) (depende de T004, T005, T007, T009, T010)
- [X] T012 [US1] Criar `ResumoFinanceiroExceptionHandler` (`@RestControllerAdvice(assignableTypes = ResumoFinanceiroController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/ResumoFinanceiroExceptionHandler.java` e criar `ResumoFinanceiroController` (`@RestController`, `@RequestMapping("/financeiro")`, `@GetMapping("/resumo")`, `@Tag`, `@SecurityRequirement`, anotações OpenAPI) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroController.java` conforme `specs/013-resumo-financeiro-periodo/contracts/resumo-financeiro-api.yaml` e `specs/013-resumo-financeiro-periodo/research.md` (R2, R5) (depende de T005, T008, T011)

**Checkpoint**: User Story 1 (MVP) funcional e testada — `GET /financeiro/resumo` consolida faturamento bruto, 60%/40%, despesas e saldo líquido com precisão `BigDecimal`.

---

## Phase 4: User Story 2 - Filtragem Exclusiva de Atendimentos Concluídos e Período Padrão do Mês Corrente (Priority: P1)

**Goal**: Garantir e comprovar que apenas atendimentos com `status = CONCLUIDO` entram na soma (excluindo `AGENDADO` e `CANCELADO`), que a janela semiaberta `[dataInicio.atStartOfDay(), dataFim.plusDays(1).atStartOfDay())` cobre ambos os dias-limite (incluindo dia único) e que omitir ambas as datas assume automaticamente o mês civil corrente via `Clock`.

**Independent Test**: Executar as expansões de `ResumoFinanceiroServiceTest` e `ResumoFinanceiroControllerSecurityAndIsolationTest` validando `StatusAtendimento.CONCLUIDO`, janela temporal exata (incluindo `dataInicio == dataFim`) e período padrão do mês corrente (mês de 30 dias e fevereiro em ano bissexto com 29 dias).

### Tests for User Story 2

- [X] T013 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroServiceTest.java` cobrindo passagem estrita de `StatusAtendimento.CONCLUIDO` (excluindo `AGENDADO` e `CANCELADO`), janela semiaberta `[dataInicio.atStartOfDay(), dataFim.plusDays(1).atStartOfDay())` (incluindo período de um único dia `dataInicio == dataFim`) e período padrão do mês civil corrente via `Clock.fixed(...)` (mês de 30 dias e fevereiro em ano bissexto com 29 dias) (depende de T011)
- [X] T014 [P] [US2] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java` cobrindo `GET /financeiro/resumo` sem query params retornando `200 OK` com `dataInicio` e `dataFim` correspondentes ao mês civil corrente conforme `specs/013-resumo-financeiro-periodo/contracts/resumo-financeiro-api.yaml` (depende de T012)

**Checkpoint**: User Stories 1 e 2 comprovadas — apenas `CONCLUIDO` compõe o faturamento e a consulta sem datas resolve automaticamente o mês corrente.

---

## Phase 5: User Story 3 - Proteção de Acesso, Isolamento Estrito Entre Cabeleireiras e Validação de Períodos (Priority: P1)

**Goal**: Comprovar de forma integrada o bloqueio imediato de requisições sem JWT válido (`401 Unauthorized` stateless, sem acessar repositórios), a rejeição padronizada `400 Bad Request` para períodos invertidos/incompletos/malformados (`405` para método não suportado) e o isolamento estrito entre Cabeleireira A e Cabeleireira B (ignorando qualquer `usuarioId` forjado na query).

**Independent Test**: Executar as expansões de `ResumoFinanceiroServiceTest`, `ResumoFinanceiroControllerSecurityAndIsolationTest` e `ResumoFinanceiroQueryContractTest` auditando validação de intervalo, autenticação JWT stateless, isolamento A vs B e filtro obrigatório por `usuario.id` e `status` nas queries JPQL.

### Tests for User Story 3

- [X] T015 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroServiceTest.java` cobrindo lançamento de `InvalidResumoFinanceiroFilterException` para `dataInicio > dataFim`, apenas `dataInicio` e apenas `dataFim` (com `verifyNoInteractions` em `atendimentoRepository` e `despesaRepository`) e uso estrito do `usuarioId` retornado por `AuthenticatedUserProvider.getCurrentUserId()` (depende de T011)
- [X] T016 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java` cobrindo `400 Bad Request` (`ApiErrorResponse`) para `dataInicio > dataFim`, período incompleto (`dataInicio` ou `dataFim` isolado) e data malformada (`dataInicio=2026-99-99`, `dataFim=abc`), `401 Unauthorized` (JWT ausente, malformado, assinatura inválida e expirado, stateless, sem tocar repositórios), `405 Method Not Allowed` (`POST /financeiro/resumo`) e isolamento estrito Cabeleireira A vs Cabeleireira B ignorando `?usuarioId=...` forjado conforme `specs/013-resumo-financeiro-periodo/contracts/resumo-financeiro-api.yaml` (depende de T012)
- [X] T017 [P] [US3] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/ResumoFinanceiroQueryContractTest.java` auditando obrigatoriedade do filtro `usuario.id = :usuarioId` nas duas queries agregadas, `a.status = :statusConcluido` em `AtendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo` e ausência de dependência circular entre `agenda` e `financeiro` conforme `specs/013-resumo-financeiro-periodo/data-model.md` (depende de T009, T010)

**Checkpoint**: Segurança stateless (`401`), validação de período (`400`/`405`) e isolamento multi-tenant comprovados em todas as camadas.

---

## Phase 6: User Story 4 - Consolidação Segura de Períodos Sem Movimentação ou Com Despesas Superiores à Receita (Priority: P2)

**Goal**: Garantir e comprovar que períodos sem movimentação retornem `0.00` (escala 2, nunca `null`) e contagem `0`, que atendimentos concluídos com valor `0.00` sejam contabilizados normalmente e que despesas superiores à parcela de 60% do salão (incluindo período só com despesas) resultem em `saldoLiquido` negativo exato.

**Independent Test**: Executar as expansões de `ResumoFinanceiroServiceTest` e `ResumoFinanceiroControllerSecurityAndIsolationTest` validando retorno `0.00` em períodos vazios (`SUM` nulo) e `saldoLiquido` negativo com escala 2 em cenários deficitários.

### Tests for User Story 4

- [X] T018 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroServiceTest.java` cobrindo período vazio (`SUM` retornando `null` e `COUNT` `0`/`null` → todos os campos monetários `0.00` em escala `2`, nunca `null`, contagem `0`), atendimentos concluídos de valor `0.00`, período somente com despesas (`saldoLiquido = -totalDespesas`) e despesas superiores a 60% do salão (`saldoLiquido < 0`) (depende de T011)
- [X] T019 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java` cobrindo `GET /financeiro/resumo` `200 OK` para período vazio (`0.00` sem `null`, contagem `0`) e para cenário com `saldoLiquido` negativo conforme `specs/013-resumo-financeiro-periodo/contracts/resumo-financeiro-api.yaml` (depende de T012)

**Checkpoint**: Todos os cenários funcionais e de borda (US1–US4) validados e cobertos por testes automatizados.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Atualização da collection Postman versionada, execução das suítes Maven (módulo `financeiro` + regressão completa), validação de fronteiras modulares e auditoria final conforme `quickstart.md`.

- [X] T020 [P] Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` ajustando metadados para 28 endpoints e adicionando a pasta `11 - Resumo Financeiro (60/40)` com os 8 requests sequenciais e assertions (período válido `200`, padrão mês corrente `200`, período vazio `0.00` `200`, isolamento Cabeleireira B `200`, intervalo invertido `400`, período incompleto `400`, data malformada `400`, sem token `401`) usando apenas `{{baseUrl}}`, `{{token}}` e `{{tokenB}}`, sem credenciais hardcoded, conforme `specs/013-resumo-financeiro-periodo/research.md` (R7) e `specs/013-resumo-financeiro-periodo/quickstart.md` (depende de T012)
- [X] T021 Executar `.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"` e `.\mvnw.cmd test -Dtest="!JujubasApplicationTests"` em `backend/`, validar sintaxe JSON e ausência de credenciais hardcoded em `backend/docs/postman/software-da-juju.postman_collection.json`, confirmar via `git diff --stat` respeito estrito às fronteiras modulares (sem mudanças em entidades, migrations, `auth`, `cliente`, `catalogo`) e validar todos os cenários de `specs/013-resumo-financeiro-periodo/quickstart.md` (depende de T013, T014, T015, T016, T017, T018, T019, T020)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — iniciar imediatamente (`T001` ∥ `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003` ∥ `T004` ∥ `T005`).
- **User Story 1 (Phase 3 — P1 🎯 MVP)**: Depende de Phase 2 (`T006` ∥ `T007` ∥ `T008` e `T009` ∥ `T010` → `T011` → `T012`).
- **User Story 2 (Phase 4 — P1)**: Depende de US1 (`T013` ∥ `T014`).
- **User Story 3 (Phase 5 — P1)**: Depende de US1 (`T015` ∥ `T016` ∥ `T017`).
- **User Story 4 (Phase 6 — P2)**: Depende de US1 (`T018` ∥ `T019`).
- **Polish (Phase 7)**: `T020` depende de `T012` (pode rodar em paralelo com US2–US4); `T021` depende de `T013`–`T020`.

### User Story Dependencies

- **User Story 1 (P1 🎯 MVP)**: Independente após Phase 2 (`GET /financeiro/resumo` funcional com cálculo 60/40 e abatimento de despesas).
- **User Story 2 (P1)**: Independentemente testável; comprova filtro estrito `CONCLUIDO`, janela temporal e período padrão do mês civil corrente via `Clock`.
- **User Story 3 (P1)**: Independentemente testável; comprova validação `400`/`405`, segurança JWT stateless (`401`) e isolamento estrito entre cabeleireiras.
- **User Story 4 (P2)**: Independentemente testável; comprova retorno `0.00` (sem `null`) em períodos vazios e `saldoLiquido` negativo exato.

### Parallel Opportunities

- **Setup**: `T001` ∥ `T002`
- **Foundational**: `T003` ∥ `T004` ∥ `T005`
- **US1 (Tests)**: `T006` ∥ `T007` ∥ `T008`
- **US1 (Queries)**: `T009` ∥ `T010` (após `T006`)
- **US2–US4 & Postman**: Em arquivos distintos podem ser distribuídos em paralelo (`T020` em paralelo com as expansões de testes; dentro de cada suíte, manter escrita sequencial por arquivo para evitar conflitos).

---

## Parallel Example: Foundational & US1

```text
# Phase 2 — Foundational em paralelo (arquivos distintos):
T003 -> backend/src/main/java/com/br/lfp/jujubas/agenda/repository/FaturamentoConcluidoResumo.java
T004 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/dto/ResumoFinanceiroResponse.java
T005 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/exception/InvalidResumoFinanceiroFilterException.java

# Phase 3 — Testes de US1 em paralelo (arquivos distintos):
T006 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/repository/ResumoFinanceiroQueryContractTest.java
T007 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/service/ResumoFinanceiroServiceTest.java
T008 -> backend/src/test/java/com/br/lfp/jujubas/financeiro/controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java

# Phase 3 — Queries agregadas de US1 em paralelo (arquivos distintos):
T009 -> backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java
T010 -> backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir Phase 1 (Setup: `T001`–`T002`) e Phase 2 (Foundational: `T003`–`T005`).
2. Concluir Phase 3 (User Story 1: `T006`–`T012` — `GET /financeiro/resumo`).
3. Validar independentemente `ResumoFinanceiroQueryContractTest`, `ResumoFinanceiroServiceTest` e `ResumoFinanceiroControllerSecurityAndIsolationTest`.

### Incremental Delivery

1. Setup + Foundational → projeção `FaturamentoConcluidoResumo`, DTO `ResumoFinanceiroResponse` e exceção `InvalidResumoFinanceiroFilterException`.
2. US1 → queries agregadas + `ResumoFinanceiroService` (60/40 `BigDecimal` `HALF_UP`) + `ResumoFinanceiroExceptionHandler` + `GET /financeiro/resumo` (MVP).
3. US2 → cobertura de filtro `CONCLUIDO`, janela semiaberta e período padrão do mês civil corrente via `Clock`.
4. US3 → cobertura de `400`/`401`/`405`, isolamento A vs B, `usuarioId` forjado ignorado e auditoria das queries.
5. US4 → cobertura de período vazio (`0.00` sem `null`) e `saldoLiquido` negativo exato.
6. Polish (`T020`–`T021`) → collection Postman atualizada (`11 - Resumo Financeiro (60/40)`), suíte Maven completa e auditoria final do diff.

---

## Notes

- Tarefas marcadas com `[P]` operam em arquivos distintos sem dependências pendentes.
- Nenhuma nova migration Flyway nem nova dependência em `backend/pom.xml` é necessária.
- `Atendimento.java`, `Despesa.java`, `DespesaService.java`, `DespesaController.java` e `DespesaExceptionHandler.java` permanecem inalterados.
- `saldoLiquido` segue a decisão de `FR-007` (Opção A): `valorSalao (60%) - totalDespesas`, preservando valores negativos.
- O arquivo `backend/docs/postman/software-da-juju-local.postman_environment.json` já contém `baseUrl`, `token` e `tokenB` e não requer alteração.
- **Resultado da execução Maven (2026-12-24)**:
  - `.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"` → **42/42** passaram (`FIN_EXIT=0`): `ResumoFinanceiroQueryContractTest` 4/4, `ResumoFinanceiroServiceTest` 13/13, `ResumoFinanceiroControllerSecurityAndIsolationTest` 7/7, `DespesaQueryContractTest` 3/3, `DespesaServiceTest` 8/8 e `DespesaControllerSecurityAndIsolationTest` 7/7.
  - `.\mvnw.cmd test -Dtest="!JujubasApplicationTests"` → **223/223** passaram (`ALL_EXIT=0`), 0 falhas, 0 erros (`BUILD SUCCESS`). `JujubasApplicationTests` foi excluído por exigir credencial externa do PostgreSQL local.
  - Ajuste colateral necessário: `DespesaQueryContractTest` foi atualizado cirurgicamente para reconhecer a 9ª `@Query` agregada (`sumValorByUsuarioIdAndPeriodo`) em `DespesaRepository`, mantendo a validação de isolamento (`d.usuario.id = :usuarioId`) e ausência de `IS NULL` em todas as 9 queries e a validação de `ORDER BY d.data DESC, d.id DESC` nas 8 listagens `findAll*`.
