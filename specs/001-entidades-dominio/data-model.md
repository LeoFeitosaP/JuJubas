# Modelo de Dados: Entidades de Domínio do Software da Juju

**Feature**: `001-entidades-dominio` | **Data**: 2026-12-11 | **Spec**: [spec.md](./spec.md) | **Pesquisa**: [research.md](./research.md)

Pacote base: `com.br.lfp.jujubas`

---

## 1. Diagrama de Relacionamentos (ER)

```mermaid
erDiagram
    usuario ||--o{ cliente : "possui"
    usuario ||--o{ servico : "possui"
    usuario ||--o{ atendimento : "possui"
    usuario ||--o{ despesa : "possui"
    cliente ||--o{ atendimento : "recebe"
    atendimento ||--o{ item_atendimento : "contem"
    servico ||--o{ item_atendimento : "referenciado_em"

    usuario {
        BIGINT id PK "IDENTITY"
        VARCHAR(150) nome "NOT NULL"
        VARCHAR(150) email "NOT NULL, UNIQUE"
        VARCHAR(255) senha_hash "NOT NULL"
        TIMESTAMP criado_em "NOT NULL"
    }

    cliente {
        BIGINT id PK "IDENTITY"
        BIGINT usuario_id FK "NOT NULL"
        VARCHAR(150) nome "NOT NULL"
        VARCHAR(20) telefone "NOT NULL"
        DATE data_nascimento "NULLABLE"
        TEXT observacoes_gerais "NULLABLE"
    }

    servico {
        BIGINT id PK "IDENTITY"
        BIGINT usuario_id FK "NOT NULL"
        VARCHAR(150) categoria "NOT NULL"
        VARCHAR(150) nome_variacao "NOT NULL"
        NUMERIC(10_2) preco_padrao "NOT NULL"
        INTEGER dias_recorrencia "NULLABLE"
    }

    atendimento {
        BIGINT id PK "IDENTITY"
        BIGINT usuario_id FK "NOT NULL"
        BIGINT cliente_id FK "NOT NULL"
        TIMESTAMP data_hora "NOT NULL"
        VARCHAR(50) status "NOT NULL"
        NUMERIC(10_2) valor_total "NOT NULL"
        TEXT anotacoes_tecnicas "NULLABLE"
    }

    item_atendimento {
        BIGINT id PK "IDENTITY"
        BIGINT atendimento_id FK "NOT NULL"
        BIGINT servico_id FK "NOT NULL"
        NUMERIC(10_2) preco_praticado "NOT NULL"
    }

    despesa {
        BIGINT id PK "IDENTITY"
        BIGINT usuario_id FK "NOT NULL"
        VARCHAR(255) descricao "NOT NULL"
        NUMERIC(10_2) valor "NOT NULL"
        DATE data "NOT NULL"
        VARCHAR(100) categoria "NULLABLE"
    }
```

---

## 2. Especificação por Pacote e Entidade

### 2.1 Pacote `com.br.lfp.jujubas.auth`

#### Entidade `Usuario` (`@Table(name = "usuario")`)

Representa a conta da cabeleireira proprietária dos registros do salão (`FR-001`, `FR-002`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `nome` | `String` | `nome` | `VARCHAR(150)` | Sim | `@Column(name = "nome", nullable = false, length = 150)` |
| `email` | `String` | `email` | `VARCHAR(150)` | Sim (Único) | `@Column(name = "email", nullable = false, unique = true, length = 150)` |
| `senhaHash` | `String` | `senha_hash` | `VARCHAR(255)` | Sim | `@Column(name = "senha_hash", nullable = false, length = 255)` |
| `criadoEm` | `LocalDateTime` | `criado_em` | `TIMESTAMP` | Sim | `@Column(name = "criado_em", nullable = false, updatable = false)`; `@PrePersist` define `LocalDateTime.now()` se nulo |

---

### 2.2 Pacote `com.br.lfp.jujubas.cliente`

#### Entidade `Cliente` (`@Table(name = "cliente")`)

Representa uma cliente atendida no salão, vinculada exclusivamente a uma `Usuario` (`FR-002`, `FR-003`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `usuario` | `Usuario` | `usuario_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` |
| `nome` | `String` | `nome` | `VARCHAR(150)` | Sim | `@Column(name = "nome", nullable = false, length = 150)` |
| `telefone` | `String` | `telefone` | `VARCHAR(20)` | Sim | `@Column(name = "telefone", nullable = false, length = 20)` |
| `dataNascimento` | `LocalDate` | `data_nascimento` | `DATE` | Não | `@Column(name = "data_nascimento")` |
| `observacoesGerais` | `String` | `observacoes_gerais` | `TEXT` | Não | `@Column(name = "observacoes_gerais", columnDefinition = "TEXT")` (sem `@Lob`) |

---

### 2.3 Pacote `com.br.lfp.jujubas.catalogo`

#### Entidade `Servico` (`@Table(name = "servico")`)

Representa um serviço e sua variação no catálogo do salão (`FR-002`, `FR-004`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `usuario` | `Usuario` | `usuario_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` |
| `categoria` | `String` | `categoria` | `VARCHAR(150)` | Sim | `@Column(name = "categoria", nullable = false, length = 150)` |
| `nomeVariacao` | `String` | `nome_variacao` | `VARCHAR(150)` | Sim | `@Column(name = "nome_variacao", nullable = false, length = 150)` |
| `precoPadrao` | `BigDecimal` | `preco_padrao` | `NUMERIC(10, 2)` | Sim | `@Column(name = "preco_padrao", nullable = false, precision = 10, scale = 2)` |
| `diasRecorrencia` | `Integer` | `dias_recorrencia` | `INTEGER` | Não | `@Column(name = "dias_recorrencia")` |

---

### 2.4 Pacote `com.br.lfp.jujubas.agenda`

#### Enum `StatusAtendimento`

Enumeração fechada dos estados permitidos no ciclo de vida de `Atendimento` (`FR-005`):

- `AGENDADO` — Atendimento agendado (estado inicial padrão).
- `CONCLUIDO` — Atendimento finalizado; único estado elegível ao faturamento 60/40 e ao cálculo de retornos pendentes.
- `CANCELADO` — Atendimento cancelado; excluído de faturamento e retornos pendentes.

**Transições de Estado Esperadas** (para governança futura nos `Services`):

| Estado Atual | Transições Válidas | Observação |
|---|---|---|
| `AGENDADO` | `CONCLUIDO`, `CANCELADO` | Fluxo normal de execução ou cancelamento |
| `CONCLUIDO` | *(estado terminal)* | Preserva histórico financeiro e ficha técnica |
| `CANCELADO` | *(estado terminal)* | Não entra em faturamento nem recorrência |

#### Entidade `Atendimento` (`@Table(name = "atendimento")`)

Representa um agendamento/atendimento realizado, sua ficha técnica e a composição de itens (`FR-006`, `FR-009`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `usuario` | `Usuario` | `usuario_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` |
| `cliente` | `Cliente` | `cliente_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "cliente_id", nullable = false)` |
| `dataHora` | `LocalDateTime` | `data_hora` | `TIMESTAMP` | Sim | `@Column(name = "data_hora", nullable = false)` |
| `status` | `StatusAtendimento` | `status` | `VARCHAR(50)` | Sim | `@Enumerated(EnumType.STRING)`, `@Column(name = "status", nullable = false, length = 50)`, default `AGENDADO` |
| `valorTotal` | `BigDecimal` | `valor_total` | `NUMERIC(10, 2)` | Sim | `@Column(name = "valor_total", nullable = false, precision = 10, scale = 2)`, default `0.00` |
| `anotacoesTecnicas` | `String` | `anotacoes_tecnicas` | `TEXT` | Não | `@Column(name = "anotacoes_tecnicas", columnDefinition = "TEXT")` (sem `@Lob`) |
| `itens` | `List<ItemAtendimento>` | — | — | Coleção | `@OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)`, inicializada com `new ArrayList<>()` |

**Métodos Auxiliares de Composição**:
- `adicionarItem(ItemAtendimento item)`: adiciona o item à lista `itens` e executa `item.setAtendimento(this)`.
- `removerItem(ItemAtendimento item)`: remove o item da lista `itens` e executa `item.setAtendimento(null)`.
- `@PrePersist`: garante `status = StatusAtendimento.AGENDADO` e `valorTotal = new BigDecimal("0.00")` quando nulos.

#### Entidade `ItemAtendimento` (`@Table(name = "item_atendimento")`)

Representa cada serviço executado em um atendimento, congelando o preço praticado (`FR-007`, `FR-008`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `atendimento` | `Atendimento` | `atendimento_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "atendimento_id", nullable = false)` |
| `servico` | `Servico` | `servico_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "servico_id", nullable = false)` |
| `precoPraticado` | `BigDecimal` | `preco_praticado` | `NUMERIC(10, 2)` | Sim | `@Column(name = "preco_praticado", nullable = false, precision = 10, scale = 2)` |

---

### 2.5 Pacote `com.br.lfp.jujubas.financeiro`

#### Entidade `Despesa` (`@Table(name = "despesa")`)

Representa uma despesa operacional do salão (`FR-002`, `FR-010`).

| Atributo Java | Tipo Java | Coluna SQL | Tipo SQL | Obrigatório | Mapeamento / Regras |
|---|---|---|---|---|---|
| `id` | `Long` | `id` | `BIGINT IDENTITY` | Sim (PK) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` |
| `usuario` | `Usuario` | `usuario_id` | `BIGINT` (FK) | Sim | `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` |
| `descricao` | `String` | `descricao` | `VARCHAR(255)` | Sim | `@Column(name = "descricao", nullable = false, length = 255)` |
| `valor` | `BigDecimal` | `valor` | `NUMERIC(10, 2)` | Sim | `@Column(name = "valor", nullable = false, precision = 10, scale = 2)` |
| `data` | `LocalDate` | `data` | `DATE` | Sim | `@Column(name = "data", nullable = false)` |
| `categoria` | `String` | `categoria` | `VARCHAR(100)` | Não | `@Column(name = "categoria", length = 100)` |

---

## 3. Regras de Validação (Jakarta Validation & Integridade)

| Entidade | Atributo | Anotações Jakarta Validation | Regra / Justificativa |
|---|---|---|---|
| `Usuario` | `nome` | `@NotBlank`, `@Size(max = 150)` | Nome obrigatório respeitando `VARCHAR(150)` |
| `Usuario` | `email` | `@NotBlank`, `@Email`, `@Size(max = 150)` | E-mail válido, único e dentro de `VARCHAR(150)` |
| `Usuario` | `senhaHash` | `@NotBlank`, `@Size(max = 255)` | Hash obrigatório dentro de `VARCHAR(255)` |
| `Usuario` | `criadoEm` | `@NotNull` | Preenchido no `@PrePersist` ou explicitamente |
| `Cliente` | `usuario` | `@NotNull` | Isolamento obrigatório por conta |
| `Cliente` | `nome` | `@NotBlank`, `@Size(max = 150)` | Nome obrigatório dentro de `VARCHAR(150)` |
| `Cliente` | `telefone` | `@NotBlank`, `@Size(max = 20)` | Telefone obrigatório dentro de `VARCHAR(20)` |
| `Servico` | `usuario` | `@NotNull` | Isolamento obrigatório por conta |
| `Servico` | `categoria` | `@NotBlank`, `@Size(max = 150)` | Categoria obrigatória dentro de `VARCHAR(150)` |
| `Servico` | `nomeVariacao` | `@NotBlank`, `@Size(max = 150)` | Variação obrigatória dentro de `VARCHAR(150)` |
| `Servico` | `precoPadrao` | `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)` | Precisão exata compatível com `NUMERIC(10, 2)` |
| `Servico` | `diasRecorrencia` | `@Positive` (quando não nulo) | Se informado, deve ser maior que zero |
| `Atendimento` | `usuario` | `@NotNull` | Isolamento obrigatório por conta |
| `Atendimento` | `cliente` | `@NotNull` | Cliente atendida obrigatória |
| `Atendimento` | `dataHora` | `@NotNull` | Data e hora obrigatórias |
| `Atendimento` | `status` | `@NotNull` | Restrito aos 3 valores de `StatusAtendimento` |
| `Atendimento` | `valorTotal` | `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)` | Precisão exata compatível com `NUMERIC(10, 2)` |
| `ItemAtendimento` | `atendimento` | `@NotNull` | Atendimento pai obrigatório |
| `ItemAtendimento` | `servico` | `@NotNull` | Serviço executado obrigatório |
| `ItemAtendimento` | `precoPraticado` | `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)` | Preço histórico exato compatível com `NUMERIC(10, 2)` |
| `Despesa` | `usuario` | `@NotNull` | Isolamento obrigatório por conta |
| `Despesa` | `descricao` | `@NotBlank`, `@Size(max = 255)` | Descrição obrigatória dentro de `VARCHAR(255)` |
| `Despesa` | `valor` | `@NotNull`, `@Positive`, `@Digits(integer = 8, fraction = 2)` | Valor monetário positivo compatível com `NUMERIC(10, 2)` |
| `Despesa` | `data` | `@NotNull` | Data de ocorrência obrigatória |
| `Despesa` | `categoria` | `@Size(max = 100)` | Opcional; quando informada, respeita `VARCHAR(100)` |

### Índices e Chaves Estrangeiras Gerenciados pela Migration V1

- Índices por conta proprietária: `idx_cliente_usuario`, `idx_servico_usuario`, `idx_atendimento_usuario`, `idx_despesa_usuario`.
- Restrição de domínio em `atendimento.status`: `chk_atendimento_status CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO'))`.
- Unicidade: `usuario.email` (`UNIQUE`).

---

## 4. Ajustes Necessários na Migration `V1__criar_tabelas_iniciais.sql`

Para que o schema inicial seja executado pelo Flyway e aprovado pelo Hibernate `ddl-auto=validate`, o arquivo atual em `backend/src/main/resources/db/migration/V1/_/_criar/_tabelas/_iniciais.sql` precisa das seguintes correções objetivas durante a implementação:

1. **Caminho plano do arquivo**: mover para `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql` e remover os diretórios aninhados `V1/_/...`.
2. **Sintaxe SQL**:
   - Remover a vírgula sobrando após `criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,` na tabela `usuario`.
   - Adicionar `;` ao final da instrução `CREATE TABLE cliente (...)`.
3. **Nulabilidade alinhada à especificação e Constituição**:
   - Remover `NOT NULL` de `cliente.data_nascimento` (`DATE`).
   - Remover `NOT NULL` de `servico.dias_recorrencia` (`INTEGER`).
