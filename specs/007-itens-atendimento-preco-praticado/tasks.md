---
description: "Lista de tarefas executáveis para implementação do card [S3-02] — Vinculação de múltiplos ItemAtendimento com preservação de preco_praticado e cálculo automático de valor_total"
---

# Tasks: Vinculação de Múltiplos Itens de Atendimento com Preservação de Preço Praticado e Cálculo Automático do Valor Total

**Input**: Design documents from `/specs/007-itens-atendimento-preco-praticado/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/atendimentos-api.yaml`, `quickstart.md`

**Tests**: Testes automatizados espelhando os subpacotes do módulo `agenda` (`entity`, `service`, `controller`) são obrigatórios nesta entrega (`spec.md` FR-016, FR-017 e Definition of Done) e precedem a implementação em cada história de usuário.

**Organization**: As tarefas estão agrupadas por história de usuário (`US1` a `US4`, todas `Priority: P1`, na ordem definida em `spec.md`) para permitir implementação, teste e validação incremental e independente de cada fatia funcional.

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

**Purpose**: Conferência das entidades e DTOs existentes entregues em `[S3-01]` e auditoria das fronteiras modulares e do schema antes da evolução do módulo `agenda`.

- [X] T001 Verificar a aderência das entidades e DTOs existentes `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/ItemAtendimento.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoRequest.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/AtendimentoResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ClienteResumoResponse.java`, `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoResponse.java` e da entidade somente leitura `backend/src/main/java/com/br/lfp/jujubas/catalogo/entity/Servico.java` às definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`Atendimento.id`, `Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.valorTotal`, `Atendimento.anotacoesTecnicas`, `Atendimento.itens`, `ItemAtendimento.id`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `ItemAtendimento.precoPraticado`, `Servico.id`, `Servico.categoria`, `Servico.nomeVariacao`, `Servico.precoPadrao`, `Servico.ativo`, `AtendimentoRequest.clienteId`, `AtendimentoRequest.dataHora`, `AtendimentoRequest.servicos`, `AtendimentoResponse.id`, `AtendimentoResponse.dataHora`, `AtendimentoResponse.status`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.anotacoesTecnicas`, `AtendimentoResponse.cliente`, `AtendimentoResponse.itens`, `ClienteResumoResponse.id`, `ClienteResumoResponse.nome`, `ClienteResumoResponse.telefone`, `ItemAtendimentoResponse.id`, `ItemAtendimentoResponse.servicoId`, `ItemAtendimentoResponse.categoria`, `ItemAtendimentoResponse.nomeVariacao`, `ItemAtendimentoResponse.precoPraticado`)
- [X] T002 [P] Auditar a preservação das fronteiras do Monólito Modular e do schema Flyway mantendo inalterados `backend/pom.xml`, `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql`, `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, `backend/src/main/java/com/br/lfp/jujubas/auth/`, `backend/src/main/java/com/br/lfp/jujubas/cliente/`, `backend/src/main/java/com/br/lfp/jujubas/catalogo/` e `backend/src/main/java/com/br/lfp/jujubas/financeiro/`, bem como as suítes `[S3-01]` existentes em `backend/src/test/java/com/br/lfp/jujubas/agenda/`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Evolução retrocompatível do contrato de entrada `ItemAtendimentoRequest` compartilhado por todas as histórias de usuário.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [X] T003 Atualizar o record `ItemAtendimentoRequest` em `backend/src/main/java/com/br/lfp/jujubas/agenda/dto/ItemAtendimentoRequest.java` adicionando o componente opcional de preço específico com suas restrições e mensagens em pt-BR e mantendo o construtor de conveniência `ItemAtendimentoRequest(Long servicoId)` conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`ItemAtendimentoRequest.servicoId`, `ItemAtendimentoRequest.precoPraticado`) e `specs/007-itens-atendimento-preco-praticado/research.md` (R1, R2)

**Checkpoint**: Contrato base de item atualizado sem quebrar compilação das suítes `[S3-01]` — as histórias de usuário podem avançar.

---

## Phase 3: User Story 1 - Registro Atômico de Atendimento com Múltiplos Serviços (Priority: P1) 🎯 MVP

**Goal**: Garantir que o registro de um atendimento vincule múltiplos `ItemAtendimento` (serviços distintos ou repetidos do próprio catálogo, mantendo cada entrada individual associada ao `Atendimento` pai e ao respectivo `Servico`) em uma única unidade atômica `@Transactional` com validação fail-fast antes do único `save` em cascata, sem gravação parcial em caso de erro em qualquer item.

**Independent Test**: Executar `AtendimentoPrecoPraticadoServiceTest` e `AtendimentoItensPrecoPraticadoContractTest` criando atendimentos com 3 serviços distintos, com serviços repetidos e com um item inválido no meio/fim da lista, comprovando persistência única em cascata de todos os itens válidos e zero gravações (`save` nunca chamado / rollback transacional) diante de falha em qualquer item.

### Tests for User Story 1

> **NOTE: Escrever estes testes PRIMEIRO e verificar sua execução antes/após a refatoração de serviço**

- [X] T004 [P] [US1] Criar `AtendimentoPrecoPraticadoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java` cobrindo gravação atômica de múltiplos serviços distintos e repetidos em uma única invocação `atendimentoRepository.save`, associação bidirecional de cada item ao atendimento e serviço corretos, verificação por reflexão de `@Transactional(readOnly = false)` em `AtendimentoService.criar`, propagação de exceção em falha de persistência e ausência total de gravação (`save` nunca chamado) quando o 2º ou 3º item da lista é inválido (depende de T003)
- [X] T005 [P] [US1] Criar `AtendimentoItensPrecoPraticadoContractTest` (`@WebMvcTest` para `AtendimentoController`) em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java` cobrindo `POST /atendimentos` com múltiplos serviços e serviços repetidos (`201 Created` retornando todos os itens), rejeição `400 Bad Request` (`ApiErrorResponse`) para lista de serviços ausente/vazia ou item nulo/sem serviço, e rejeição `404 Not Found` uniforme quando qualquer item da lista referencia serviço indisponível conforme `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` (depende de T003)

### Implementation for User Story 1

- [X] T006 [US1] Refatorar a preparação fail-fast de itens em `AtendimentoService.criar` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` para validar cliente e todos os serviços solicitados (com cache por serviço na requisição, preservando cada entrada individual da lista inclusive repetições) antes de associar os itens via `novoAtendimento.adicionarItem` e executar o único `atendimentoRepository.save` sob `@Transactional`, conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`Atendimento.usuario`, `Atendimento.cliente`, `Atendimento.dataHora`, `Atendimento.status`, `Atendimento.itens`, `ItemAtendimento.atendimento`, `ItemAtendimento.servico`, `AtendimentoRequest.clienteId`, `AtendimentoRequest.dataHora`, `AtendimentoRequest.servicos`, `ItemAtendimentoRequest.servicoId`) e `specs/007-itens-atendimento-preco-praticado/research.md` (R5, R7) (depende de T004, T005)

**Checkpoint**: User Story 1 funcional e verificada — múltiplos itens são resolvidos fail-fast e gravados atomicamente em subpacotes de teste espelhados.

---

## Phase 4: User Story 2 - Preservação do Preço Praticado (Fotografia do Preço) (Priority: P1)

**Goal**: Encapsular em `ItemAtendimento.registrar(Servico, BigDecimal)` a fotografia imutável do preço no momento do registro (copiando o preço padrão vigente do catálogo na ausência de preço específico, ou gravando o preço específico opcional — inclusive cortesia zero — sem alterar o cadastro do serviço), assegurando que futuros reajustes, renomeações ou inativações no módulo `catalogo` nunca alterem itens já gravados.

**Independent Test**: Executar `AtendimentoValorTotalDomainTest`, `AtendimentoPrecoPraticadoServiceTest` e `AtendimentoItensPrecoPraticadoContractTest` registrando atendimentos com preços copiados do catálogo e preços específicos mistos, alterando em seguida `Servico.precoPadrao` / `ativo` na instância do catálogo e confirmando que o preço praticado permanece idêntico nas entidades e em `GET /atendimentos` / `GET /atendimentos/{id}`, além da rejeição `400` para preços específicos inválidos.

### Tests for User Story 2

> **NOTE: Escrever estes testes PRIMEIRO e confirmar que falham antes da implementação de `ItemAtendimento.registrar`**

- [X] T007 [P] [US2] Criar `AtendimentoValorTotalDomainTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java` testando `ItemAtendimento.registrar(Servico, BigDecimal)` para cópia do preço padrão vigente quando `precoInformado` é nulo, uso de preço específico (desconto e cortesia `0.00`) sem mutar o `Servico`, normalização em escala 2 sem arredondamento silencioso, preservação do snapshot após mutação posterior do preço no `Servico` e rejeição de `servico` nulo (depende de T006)
- [X] T008 [P] [US2] Expandir `AtendimentoPrecoPraticadoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java` cobrindo atendimentos com itens mistos (preço padrão + preço específico + serviço repetido com preços distintos) e comprovando que mutar o preço padrão, o nome/variação ou o estado ativo na instância de `Servico` após `criar` não altera o preço praticado persistido nem o retorno de `buscarPorId` e `listar` conforme `specs/007-itens-atendimento-preco-praticado/research.md` (R6) (depende de T006)
- [X] T009 [P] [US2] Expandir `AtendimentoItensPrecoPraticadoContractTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java` cobrindo `POST /atendimentos` com `precoPraticado` específico (desconto e cortesia `0.00`) misturado a itens sem preço informado (`201 Created`) e rejeição `400 Bad Request` (`ApiErrorResponse` com `fieldErrors` em `servicos[i].precoPraticado`) para valor negativo, mais de 2 casas decimais, mais de 8 dígitos inteiros ou tipo não numérico conforme `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` (depende de T006)

### Implementation for User Story 2

- [X] T010 [US2] Implementar a fábrica estática `ItemAtendimento.registrar(Servico servico, BigDecimal precoInformado)` em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/ItemAtendimento.java` conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`ItemAtendimento.servico`, `ItemAtendimento.precoPraticado`, `Servico.precoPadrao`) e `specs/007-itens-atendimento-preco-praticado/research.md` (R3) (depende de T007, T008, T009)
- [X] T011 [US2] Integrar `ItemAtendimento.registrar(servico, itemRequest.precoPraticado())` em `AtendimentoService.criar` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` substituindo a montagem manual de `ItemAtendimento` conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`ItemAtendimentoRequest.servicoId`, `ItemAtendimentoRequest.precoPraticado`, `ItemAtendimento.servico`, `ItemAtendimento.precoPraticado`, `Servico.precoPadrao`) (depende de T010)

**Checkpoint**: User Stories 1 e 2 funcionais — fotografia de `precoPraticado` (padrão ou específico) encapsulada no domínio e imune a reajustes posteriores no catálogo.

---

## Phase 5: User Story 3 - Cálculo Automático e Confiável do Valor Total (Priority: P1)

**Goal**: Encapsular em `Atendimento.recalcularValorTotal()` o cálculo exclusivo no backend do valor total do atendimento como a soma exata dos preços praticados de todos os itens vinculados, ignorando qualquer valor total enviado pelo cliente e retornando o total calculado e os itens detalhados em `POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}`.

**Independent Test**: Executar `AtendimentoValorTotalDomainTest`, `AtendimentoPrecoPraticadoServiceTest` e `AtendimentoItensPrecoPraticadoContractTest` somando itens com centavos (`45.50 + 120.00 + 60.25 = 225.75`), itens de cortesia (`0.00`) e payloads injetando `"valorTotal": 1.00`, confirmando soma exata persistida e retornada nas rotas de criação, listagem e detalhamento.

### Tests for User Story 3

> **NOTE: Escrever estes testes PRIMEIRO e confirmar que falham antes da implementação de `Atendimento.recalcularValorTotal()`**

- [X] T012 [P] [US3] Expandir `AtendimentoValorTotalDomainTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java` testando `Atendimento.recalcularValorTotal()` para soma exata com centavos (`45.50 + 120.00 + 60.25 = 225.75`), atendimento apenas com itens de cortesia (`0.00`), lista de itens vazia (`0.00`) e manutenção do invariante de escala 2 sem perda de centavos (depende de T011)
- [X] T013 [P] [US3] Expandir `AtendimentoPrecoPraticadoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java` comprovando que o valor total persistido corresponde à soma exata dos itens (padrão, específico, cortesia e repetidos) e permanece inalterado em `buscarPorId` e `listar` após reajuste de preço padrão no catálogo (depende de T011)
- [X] T014 [P] [US3] Expandir `AtendimentoItensPrecoPraticadoContractTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java` comprovando que `"valorTotal"` arbitrário enviado no JSON de `POST /atendimentos` é ignorado e que `POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}` retornam o total calculado e o detalhamento completo de cada item conforme `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` (depende de T011)

### Implementation for User Story 3

- [X] T015 [P] [US3] Implementar o método de domínio `recalcularValorTotal()` em `backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java` conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`Atendimento.valorTotal`, `Atendimento.itens`, `ItemAtendimento.precoPraticado`) e `specs/007-itens-atendimento-preco-praticado/research.md` (R3) (depende de T012, T013, T014)
- [X] T016 [US3] Atualizar `AtendimentoService.criar` em `backend/src/main/java/com/br/lfp/jujubas/agenda/service/AtendimentoService.java` para definir o total exclusivamente por `novoAtendimento.recalcularValorTotal()` antes de `atendimentoRepository.save`, removendo o acumulador manual inline e preservando o mapeamento para `AtendimentoResponse` e `ItemAtendimentoResponse` conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`Atendimento.valorTotal`, `AtendimentoResponse.valorTotal`, `AtendimentoResponse.itens`, `ItemAtendimentoResponse.id`, `ItemAtendimentoResponse.servicoId`, `ItemAtendimentoResponse.categoria`, `ItemAtendimentoResponse.nomeVariacao`, `ItemAtendimentoResponse.precoPraticado`) (depende de T015)
- [X] T017 [P] [US3] Atualizar as anotações OpenAPI (`@Operation` e `@ApiResponses`) de `POST /atendimentos` em `backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java` documentando o `precoPraticado` opcional por item, o cálculo exclusivo de `valorTotal` no servidor e a recusa atômica sem gravação parcial conforme `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` (depende de T012, T013, T014)

**Checkpoint**: User Stories 1, 2 e 3 funcionais — soma monetária encapsulada em `Atendimento.recalcularValorTotal()` e blindada contra manipulação externa.

---

## Phase 6: User Story 4 - Isolamento de Domínio na Vinculação de Serviços (Priority: P1)

**Goal**: Garantir isolamento estrito por cabeleireira autenticada via JWT em toda vinculação de múltiplos serviços (com ou sem preço específico), bloqueando solicitações sem credencial válida (`401 Unauthorized`) e recusando atomicamente com `404 Not Found` uniforme (anti-enumeração, zero gravação parcial e zero vazamento de existência ou preço) qualquer tentativa de incluir serviço de outra profissional ou inativo.

**Independent Test**: Executar os cenários de isolamento multi-cabeleireira (**Cabeleireira A** vs. **Cabeleireira B**) em `AtendimentoPrecoPraticadoServiceTest` e `AtendimentoItensPrecoPraticadoContractTest` tentando vincular serviço de B isolado ou misturado com serviços válidos de A (com e sem `precoPraticado` informado) e enviando requisições sem JWT válido.

### Tests for User Story 4

- [X] T018 [P] [US4] Expandir `AtendimentoPrecoPraticadoServiceTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java` comprovando que qualquer item referenciando serviço de outra cabeleireira, inexistente ou inativo (mesmo acompanhado de serviços próprios válidos e de `precoPraticado` específico) lança `DomainResourceNotFoundException` via `DomainOwnershipGuard` e nunca invoca `atendimentoRepository.save`, conforme as definições canônicas de `specs/007-itens-atendimento-preco-praticado/data-model.md` (`Atendimento.usuario`, `Servico.id`, `Servico.ativo`, `ItemAtendimentoRequest.servicoId`, `ItemAtendimentoRequest.precoPraticado`) (depende de T016)
- [X] T019 [P] [US4] Expandir `AtendimentoItensPrecoPraticadoContractTest` em `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java` com matriz multi-cabeleireira (**Cabeleireira A** vs. **Cabeleireira B** via `TestJwtSupport`): bloqueio `401 Unauthorized` sem JWT, com token malformado, assinatura inválida ou expirado antes das regras de cálculo; bloqueio `404 Not Found` uniforme (`ApiErrorResponse` sem vazar existência ou preço de B) ao misturar serviço de B com serviços de A; e ignorância de `usuarioId` e `status` enviados no JSON conforme `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` (depende de T016, T017)

**Checkpoint**: Todas as histórias de usuário (`US1`, `US2`, `US3` e `US4`) estão implementadas e verificadas em subpacotes espelhados do módulo `agenda`.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Execução completa da suíte Maven, verificação de zero regressões nas suítes anteriores e auditoria final de fronteiras modulares e contratos.

- [X] T020 Executar a suíte completa `.\mvnw.cmd test` a partir de `backend/` (`backend/pom.xml`) confirmando aprovação de 100% das novas suítes espelhadas (`backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java`, `backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java`, `backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java`), das suítes `[S3-01]` em `backend/src/test/java/com/br/lfp/jujubas/agenda/` e dos testes de `auth`, `cliente`, `catalogo` e `domain` (depende de T018, T019)
- [X] T021 Auditar o diff final contra `specs/007-itens-atendimento-preco-praticado/contracts/atendimentos-api.yaml` e `specs/007-itens-atendimento-preco-praticado/quickstart.md`, confirmando que todas as alterações de código e testes permaneceram restritas a `backend/src/main/java/com/br/lfp/jujubas/agenda/` e `backend/src/test/java/com/br/lfp/jujubas/agenda/` (depende de T020)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — inicia imediatamente (`T001`, `T002`).
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`T003`).
- **User Story 1 — Registro Atômico Multi-Item (Phase 3, P1 🎯 MVP)**: Depende de `T003` (Phase 2).
- **User Story 2 — Fotografia de `precoPraticado` (Phase 4, P1)**: Depende de `T003` (e integra-se em `AtendimentoService.criar` após `T006` para evitar conflito no mesmo arquivo).
- **User Story 3 — Cálculo Automático de `valorTotal` (Phase 5, P1)**: Depende de `T003` (a fábrica `Atendimento.recalcularValorTotal()` em `T015` e o controller em `T017` são independentes de arquivo; `T016` atualiza `AtendimentoService.criar` após `T011`).
- **User Story 4 — Isolamento Multi-Cabeleireira (Phase 6, P1)**: Depende de `T016` e `T017` para validar a matriz completa sobre o fluxo consolidado de criação com preço específico e cálculo automático.
- **Polish (Phase 7)**: Depende da conclusão de todas as fases anteriores (`T001`–`T019`).

### User Story Dependencies

- **US1 (P1)**: Independente após Phase 2 — entrega o incremento MVP de registro atômico multi-item fail-fast.
- **US2 (P1)**: Adiciona `ItemAtendimento.registrar` em `ItemAtendimento.java` (independente) e conecta o preço específico/snapshot em `AtendimentoService.criar`; testável de forma independente quanto à imutabilidade frente a reajustes no catálogo.
- **US3 (P1)**: Adiciona `Atendimento.recalcularValorTotal()` em `Atendimento.java` (independente) e conecta o cálculo exclusivo no servidor em `AtendimentoService.criar`; testável de forma independente quanto à precisão de centavos e ignorância de `valorTotal` externo.
- **US4 (P1)**: Comprova transversalmente proteção JWT (`401`) e isolamento anti-enumeração (`404` sem gravação parcial nem vazamento de preço) em listas multi-item com e sem preço específico.

### Within Each User Story

- Testes automatizados escritos primeiro (verificando falha/ausência do comportamento antes da implementação).
- Métodos de domínio nas entidades (`ItemAtendimento`, `Atendimento`) antes da orquestração em `AtendimentoService`.
- Regras de serviço antes ou em paralelo com ajustes de documentação no controller (`AtendimentoController`).

### Parallel Opportunities

- **Phase 1**: `T001` e `T002` podem executar em paralelo.
- **Phase 3 (US1)**: `T004` (`agenda/service/...Test.java`) e `T005` (`agenda/controller/...Test.java`) atuam em arquivos distintos e podem executar em paralelo.
- **Phase 4 (US2)**: `T007` (`agenda/entity/...Test.java`), `T008` (`agenda/service/...Test.java`) e `T009` (`agenda/controller/...Test.java`) atuam em três arquivos distintos e podem executar em paralelo.
- **Phase 5 (US3)**: `T012`, `T013` e `T014` podem executar em paralelo; na implementação, `T015` (`Atendimento.java`) e `T017` (`AtendimentoController.java`) também podem executar em paralelo.
- **Phase 6 (US4)**: `T018` (`agenda/service/...Test.java`) e `T019` (`agenda/controller/...Test.java`) podem executar em paralelo.
- **Entre entidades de US2 e US3**: Se houver mais de um desenvolvedor após `T003`, `ItemAtendimento.registrar` (`ItemAtendimento.java`) e `Atendimento.recalcularValorTotal` (`Atendimento.java`) residem em entidades distintas sem conflito de arquivo.

---

## Parallel Examples

### Parallel Example: User Story 1

```bash
# Executar em paralelo os testes espelhados de serviço e contrato da US1:
Task: "T004 [P] [US1] Criar AtendimentoPrecoPraticadoServiceTest em backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java"
Task: "T005 [P] [US1] Criar AtendimentoItensPrecoPraticadoContractTest em backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java"
```

### Parallel Example: User Story 2

```bash
# Executar em paralelo os testes das 3 camadas espelhadas da US2:
Task: "T007 [P] [US2] Criar AtendimentoValorTotalDomainTest em backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java"
Task: "T008 [P] [US2] Expandir AtendimentoPrecoPraticadoServiceTest em backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java"
Task: "T009 [P] [US2] Expandir AtendimentoItensPrecoPraticadoContractTest em backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java"
```

### Parallel Example: User Story 3

```bash
# Executar em paralelo os testes das 3 camadas espelhadas da US3:
Task: "T012 [P] [US3] Expandir AtendimentoValorTotalDomainTest em backend/src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java"
Task: "T013 [P] [US3] Expandir AtendimentoPrecoPraticadoServiceTest em backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java"
Task: "T014 [P] [US3] Expandir AtendimentoItensPrecoPraticadoContractTest em backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java"

# Executar em paralelo a regra na entidade Atendimento e a documentação OpenAPI no controller:
Task: "T015 [P] [US3] Implementar recalcularValorTotal() em backend/src/main/java/com/br/lfp/jujubas/agenda/entity/Atendimento.java"
Task: "T017 [P] [US3] Atualizar anotações OpenAPI em backend/src/main/java/com/br/lfp/jujubas/agenda/controller/AtendimentoController.java"
```

### Parallel Example: User Story 4

```bash
# Executar em paralelo as verificações de isolamento em serviço e controller da US4:
Task: "T018 [P] [US4] Expandir AtendimentoPrecoPraticadoServiceTest em backend/src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java"
Task: "T019 [P] [US4] Expandir AtendimentoItensPrecoPraticadoContractTest em backend/src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java"
```

---

## Implementation Strategy

### MVP First (Phase 1 + Phase 2 + User Story 1)

1. Concluir Phase 1 (`T001`–`T002`) conferindo entidades, DTOs e fronteiras modulares.
2. Concluir Phase 2 (`T003`) evoluindo `ItemAtendimentoRequest` de forma retrocompatível com `[S3-01]`.
3. Concluir Phase 3 (`T004`–`T006`) consolidando e testando a gravação atômica fail-fast de múltiplos itens.
4. **STOP and VALIDATE**: Executar `.\mvnw.cmd test "-Dtest=com.br.lfp.jujubas.agenda.**.*Test"` em `backend/` confirmando que tanto os novos testes quanto as suítes `[S3-01]` passam.

### Incremental Delivery

1. Setup + Foundational (`T001`–`T003`) → DTO `ItemAtendimentoRequest` pronto e retrocompatível.
2. US1 (`T004`–`T006`) → Gravação atômica multi-item e rollback fail-fast comprovados (MVP).
3. US2 (`T007`–`T011`) → Fotografia `ItemAtendimento.registrar` (catálogo + preço específico/cortesia) blindada contra reajustes futuros.
4. US3 (`T012`–`T017`) → Cálculo exclusivo no servidor via `Atendimento.recalcularValorTotal()` e documentação OpenAPI v1.1.0.
5. US4 (`T018`–`T019`) → Isolamento estrito multi-cabeleireira (`401`/`404` anti-enumeração) sobre itens e preços.
6. Polish (`T020`–`T021`) → Suíte completa do backend 100% verde e auditoria de conformidade modular.

### Parallel Team Strategy

1. Equipe conclui Setup + Foundational (`T001`–`T003`).
2. Enquanto um desenvolvedor implementa os métodos puros de domínio em `ItemAtendimento.java` e `Atendimento.java` + `AtendimentoValorTotalDomainTest.java`, outro prepara os cenários de contrato e isolamento em `AtendimentoItensPrecoPraticadoContractTest.java` + `AtendimentoController.java`.
3. Em seguida, a orquestração em `AtendimentoService.java` e `AtendimentoPrecoPraticadoServiceTest.java` integra as fábricas de domínio e fecha a suíte completa (`T020`–`T021`).

---

## Notes

- `[P]` indica tarefas em arquivos distintos sem dependência de tarefas pendentes na mesma etapa.
- `[US1]`, `[US2]`, `[US3]` e `[US4]` mapeiam diretamente as quatro histórias de usuário de `specs/007-itens-atendimento-preco-praticado/spec.md`.
- As novas classes de teste espelham exatamente os subpacotes de produção (`agenda/entity`, `agenda/service`, `agenda/controller`), mantendo intactas as três classes de teste `[S3-01]` na raiz de `agenda/`.
- Conforme FR-015, nenhum endpoint `PUT`/`PATCH` de substituição de itens é criado nesta entrega.
- Nenhuma nova dependência Maven e nenhuma nova migration Flyway são adicionadas.
