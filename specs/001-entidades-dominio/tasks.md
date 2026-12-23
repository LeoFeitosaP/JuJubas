---
description: "Lista de tarefas executáveis para implementação das entidades de domínio do Software da Juju"
---

# Tasks: Entidades de Domínio do Software da Juju

**Input**: Design documents from `/specs/001-entidades-dominio/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `quickstart.md`

**Tests**: A especificação prioriza validação estrutural na inicialização (`ddl-auto=validate`) e testes unitários de mapeamento/validação na fase final de verificação conforme `quickstart.md`.

**Organization**: As tarefas estão organizadas por história de usuário para permitir implementação e validação incremental e independente de cada fatia de domínio.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Recursos e migrations**: `backend/src/main/resources/`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Conferência da estrutura modular existente e das dependências necessárias antes da implementação.

- [X] T001 Verificar a estrutura de pacotes de domínio existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`) e dependências Maven/Lombok em backend/pom.xml conforme specs/001-entidades-dominio/plan.md

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Infraestrutura de banco e configuração JPA obrigatória antes da implementação das entidades.

**⚠️ CRITICAL**: Nenhuma história de usuário deve iniciar validação de schema antes da conclusão desta fase.

- [X] T002 Regularizar a migration inicial movendo backend/src/main/resources/db/migration/V1/_/_criar/_tabelas/_iniciais.sql para backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql, removendo os diretórios aninhados espúrios, corrigindo os erros de sintaxe SQL e alinhando a nulabilidade conforme specs/001-entidades-dominio/data-model.md (Seção 4) para Cliente.dataNascimento e Servico.diasRecorrencia
- [X] T003 [P] Ajustar backend/src/main/resources/application.properties mantendo spring.jpa.hibernate.ddl-auto=validate e adicionando spring.jpa.open-in-view=false conforme specs/001-entidades-dominio/research.md (Seção 4)

**Checkpoint**: Fundação pronta — a implementação das entidades por história de usuário pode prosseguir.

---

## Phase 3: User Story 1 - Estruturação de Conta da Profissional e Isolamento de Dados (Priority: P1) 🎯 MVP

**Goal**: Modelar a entidade raiz `Usuario` como âncora única de propriedade dos registros do salão.

**Independent Test**: Validar isoladamente que `Usuario` possui identificador único gerado automaticamente, nome, e-mail único, hash de senha e data/hora de criação preenchida automaticamente via `@PrePersist`, além de `equals`/`hashCode` seguro para proxies JPA e regras Jakarta Validation compatíveis com `specs/001-entidades-dominio/data-model.md`.

### Implementation for User Story 1

- [X] T004 [US1] Implementar a entidade JPA Usuario com Lombok seguro, callback @PrePersist e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/auth/Usuario.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para Usuario.id, Usuario.nome, Usuario.email, Usuario.senhaHash e Usuario.criadoEm

**Checkpoint**: A entidade `Usuario` está pronta e serve de âncora obrigatória para todas as entidades raiz do salão.

---

## Phase 4: User Story 2 - Cadastro de Clientes e Catálogo de Serviços com Recorrência (Priority: P1)

**Goal**: Modelar as entidades `Cliente` (com aniversário opcional e observações em texto longo) e `Servico` (com preço padrão em `BigDecimal` e recorrência opcional em dias), ambas vinculadas obrigatoriamente a `Usuario`.

**Independent Test**: Validar isoladamente que `Cliente` e `Servico` possuem associação `@ManyToOne(fetch = FetchType.LAZY, optional = false)` com `Usuario`, aceitam valores nulos nos campos opcionais (`dataNascimento`, `observacoesGerais`, `diasRecorrencia`), mapeiam `observacoes_gerais` como `TEXT` sem `@Lob` e preservam precisão monetária `(10, 2)` em `precoPadrao`.

### Implementation for User Story 2

- [X] T005 [P] [US2] Implementar a entidade JPA Cliente com Lombok seguro, associação LAZY obrigatória para Usuario, mapeamento TEXT sem @Lob e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/cliente/Cliente.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para Cliente.id, Cliente.usuario, Cliente.nome, Cliente.telefone, Cliente.dataNascimento e Cliente.observacoesGerais
- [X] T006 [P] [US2] Implementar a entidade JPA Servico com Lombok seguro, associação LAZY obrigatória para Usuario e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/catalogo/Servico.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para Servico.id, Servico.usuario, Servico.categoria, Servico.nomeVariacao, Servico.precoPadrao e Servico.diasRecorrencia

**Checkpoint**: As entidades de CRM (`Cliente`) e Catálogo (`Servico`) estão prontas e testáveis de forma independente.

---

## Phase 5: User Story 3 - Registro de Atendimentos, Itens Praticados e Ficha Técnica (Priority: P2)

**Goal**: Modelar o ciclo de vida (`StatusAtendimento`), o registro de `Atendimento` com ficha técnica e composição bidirecional de itens, e `ItemAtendimento` congelando o `precoPraticado`.

**Independent Test**: Validar isoladamente `StatusAtendimento` com exatamente 3 valores (`AGENDADO`, `CONCLUIDO`, `CANCELADO`), todas as associações `@ManyToOne` configuradas com `FetchType.LAZY`, `@Enumerated(EnumType.STRING)`, `anotacoes_tecnicas` como `TEXT` sem `@Lob`, `@PrePersist` inicializando status `AGENDADO` e `valorTotal` `0.00`, e sincronização bidirecional `adicionarItem`/`removerItem` com `cascade = CascadeType.ALL` e `orphanRemoval = true`.

### Implementation for User Story 3

- [X] T007 [P] [US3] Criar o enum StatusAtendimento em backend/src/main/java/com/br/lfp/jujubas/agenda/StatusAtendimento.java conforme a definição canônica de StatusAtendimento em specs/001-entidades-dominio/data-model.md
- [X] T008 [US3] Implementar a entidade JPA Atendimento com Lombok seguro, associações LAZY obrigatórias, mapeamento TEXT sem @Lob, callback @PrePersist, helpers bidirecionais adicionarItem/removerItem e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/agenda/Atendimento.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para Atendimento.id, Atendimento.usuario, Atendimento.cliente, Atendimento.dataHora, Atendimento.status, Atendimento.valorTotal, Atendimento.anotacoesTecnicas e Atendimento.itens
- [X] T009 [US3] Implementar a entidade JPA ItemAtendimento com Lombok seguro, associações LAZY obrigatórias para Atendimento e Servico e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/agenda/ItemAtendimento.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para ItemAtendimento.id, ItemAtendimento.atendimento, ItemAtendimento.servico e ItemAtendimento.precoPraticado

**Checkpoint**: O núcleo operacional da Agenda (`StatusAtendimento`, `Atendimento`, `ItemAtendimento`) está completo e íntegro.

---

## Phase 6: User Story 4 - Registro de Despesas Operacionais do Salão (Priority: P3)

**Goal**: Modelar a entidade `Despesa` associada obrigatoriamente a `Usuario`, com valor monetário exato em `BigDecimal`, data em `LocalDate` e categoria opcional.

**Independent Test**: Validar isoladamente que `Despesa` exige `usuario`, `descricao`, `valor` positivo em `BigDecimal(10, 2)` e `data` (`LocalDate`), permite `categoria` nula ou até 100 caracteres e utiliza `FetchType.LAZY` na associação com `Usuario`.

### Implementation for User Story 4

- [X] T010 [P] [US4] Implementar a entidade JPA Despesa com Lombok seguro, associação LAZY obrigatória para Usuario e equals/hashCode proxy-safe em backend/src/main/java/com/br/lfp/jujubas/financeiro/Despesa.java, aplicando as definições canônicas de specs/001-entidades-dominio/data-model.md para Despesa.id, Despesa.usuario, Despesa.descricao, Despesa.valor, Despesa.data e Despesa.categoria

**Checkpoint**: Todas as histórias de usuário (US1 a US4) têm suas entidades implementadas e validáveis de forma independente.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Verificação automatizada de mapeamento/validação, aderência estrita ao escopo e execução do guia de validação.

- [X] T011 Criar a suíte de testes unitários de metadados JPA, FetchType.LAZY, composição bidirecional Atendimento/ItemAtendimento, @PrePersist, equals/hashCode proxy-safe e Jakarta Validation em backend/src/test/java/com/br/lfp/jujubas/domain/DomainEntitiesMappingTest.java cobrindo todas as entidades definidas em specs/001-entidades-dominio/data-model.md
- [X] T012 Executar a validação ponta a ponta dos cenários de compilação, testes unitários (.\mvnw.cmd test), conferência de escopo (zero Controllers/Services/Repositories) e inicialização com Flyway + ddl-auto=validate conforme specs/001-entidades-dominio/quickstart.md

---

## Dependencies & Execution Order

### Phase Dependencies

```text
Phase 1 (Setup: T001)
  └──▶ Phase 2 (Foundational: T002, T003)
         └──▶ Phase 3 (US1 - Usuario: T004)
                ├──▶ Phase 4 (US2 - Cliente/Servico: T005, T006)
                │      └──▶ Phase 5 (US3 - Agenda: T007, T008, T009)
                └──▶ Phase 6 (US4 - Despesa: T010)
                       └──▶ Phase 7 (Polish & Validation: T011, T012)
```

- **Setup (Phase 1)**: Sem dependências; inicia imediatamente.
- **Foundational (Phase 2)**: Depende da Phase 1; bloqueia a validação integrada das histórias de usuário.
- **User Story 1 (Phase 3)**: Depende da Phase 2; desbloqueia US2, US3 e US4 por fornecer a entidade `Usuario`.
- **User Story 2 (Phase 4)** e **User Story 4 (Phase 6)**: Dependem apenas de `Usuario` (US1) e podem executar em paralelo entre si.
- **User Story 3 (Phase 5)**: Depende de US1 (`Usuario`) e US2 (`Cliente`, `Servico`), pois `Atendimento` referencia `Cliente` e `ItemAtendimento` referencia `Servico`.
- **Polish (Phase 7)**: Depende da conclusão de todas as entidades e enum (`T004`–`T010`).

### Within Each User Story

- `T007` (`StatusAtendimento`) pode iniciar em paralelo e deve existir antes de compilar `T008` (`Atendimento`).
- Em `T008` e `T009`, como `Atendimento` referencia `List<ItemAtendimento>` e `ItemAtendimento` referencia `Atendimento`, ambos os arquivos devem estar presentes antes da compilação Maven (`T011`/`T012`).

### Parallel Opportunities

- **Phase 2**: `T002` (migration SQL) e `T003` (`application.properties`) atuam em arquivos distintos e podem rodar em paralelo.
- **Pós-US1 (`T004`)**: `T005` (`Cliente`), `T006` (`Servico`), `T007` (`StatusAtendimento`) e `T010` (`Despesa`) operam em arquivos separados e podem rodar em paralelo.

---

## Parallel Examples

```text
# Paralelo na Phase 2 (Foundational):
Task: "T002 Regularizar a migration inicial ... em backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql"
Task: "T003 [P] Ajustar backend/src/main/resources/application.properties ..."

# Paralelo após conclusão de T004 (Usuario):
Task: "T005 [P] [US2] Implementar a entidade JPA Cliente ... em backend/.../cliente/Cliente.java"
Task: "T006 [P] [US2] Implementar a entidade JPA Servico ... em backend/.../catalogo/Servico.java"
Task: "T007 [P] [US3] Criar o enum StatusAtendimento em backend/.../agenda/StatusAtendimento.java"
Task: "T010 [P] [US4] Implementar a entidade JPA Despesa ... em backend/.../financeiro/Despesa.java"
```

---

## Implementation Strategy

### MVP First (Phase 1 + Phase 2 + User Story 1)

1. Concluir Phase 1 (`T001`) e Phase 2 (`T002`, `T003`) para garantir ambiente, propriedades e migration V1 válidos.
2. Implementar User Story 1 (`T004` — `Usuario`).
3. Validar compilação e aderência de `Usuario` ao `data-model.md` antes de expandir os módulos dependentes.

### Incremental Delivery

1. Setup + Foundational (`T001`–`T003`) → base pronta.
2. US1 (`T004`) → âncora de multi-tenancy (`usuario_id`).
3. US2 (`T005`, `T006`) + US4 (`T010`) → módulos de Clientes, Catálogo e Financeiro.
4. US3 (`T007`–`T009`) → núcleo da Agenda (`Atendimento` + `ItemAtendimento`).
5. Polish (`T011`, `T012`) → suíte unitária e validação completa via `quickstart.md`.

### Parallel Team Strategy

Com mais de um desenvolvedor após `T004`:
- Dev A: `T005` (`Cliente`) + `T006` (`Servico`) e depois `T008`/`T009` (`Atendimento`/`ItemAtendimento`).
- Dev B: `T007` (`StatusAtendimento`), `T010` (`Despesa`) e preparação de `T011` (`DomainEntitiesMappingTest`).

---

## Notes

- **Escopo estrito (`FR-015` / `SC-006`)**: Não criar classes de `Controller`, `Service`, `Repository` ou DTOs nesta entrega.
- **Proibições explícitas**: Não usar `@Data` nem `@EqualsAndHashCode` automático do Lombok nas entidades JPA; não usar `@Lob` em colunas `TEXT`.
- Todas as definições detalhadas de tipos, comprimentos, nulabilidade, precisão decimal e anotações de validação residem em `specs/001-entidades-dominio/data-model.md`.
