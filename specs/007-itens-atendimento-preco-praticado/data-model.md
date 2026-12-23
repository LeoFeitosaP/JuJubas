# Modelo de Dados e Contratos Internos (Phase 1): Itens de Atendimento com Preço Praticado

**Feature**: `007-itens-atendimento-preco-praticado` | **Card**: `[S3-02]` | **Data**: 2026-12-23 | **Plano**: [plan.md](./plan.md) | **Pesquisa**: [research.md](./research.md)

> [!NOTE]
> Nenhuma alteração de schema: as tabelas `atendimento` e `item_atendimento` da `V1__criar_tabelas_iniciais.sql` já atendem integralmente (`valor_total NUMERIC(10,2) NOT NULL`, `preco_praticado NUMERIC(10,2) NOT NULL`). Nenhuma nova migration Flyway.

---

## 1. Entidades Persistidas (módulo `agenda`)

### 1.1 `Atendimento` (`agenda/entity/Atendimento.java`) — atualizada (somente comportamento)

| Campo | Tipo Java | Coluna | Regras |
|---|---|---|---|
| `id` | `Long` | `id` (identity) | gerado |
| `usuario` | `Usuario` (LAZY) | `usuario_id` | sempre a profissional autenticada |
| `cliente` | `Cliente` (LAZY) | `cliente_id` | ativa e própria na criação |
| `dataHora` | `LocalDateTime` | `data_hora` | obrigatória |
| `status` | `StatusAtendimento` | `status` | `AGENDADO` na criação |
| `valorTotal` | `BigDecimal` | `valor_total NUMERIC(10,2)` | `@PositiveOrZero`, `@Digits(8,2)`; **sempre** = Σ `itens[].precoPraticado`, definido apenas por `recalcularValorTotal()` |
| `anotacoesTecnicas` | `String` | `anotacoes_tecnicas` | fora do escopo (`[S3-04]`) |
| `itens` | `List<ItemAtendimento>` | — | `@OneToMany(mappedBy="atendimento", cascade=ALL, orphanRemoval=true)` |

**Novo comportamento de domínio**:

| Método | Contrato |
|---|---|
| `adicionarItem(ItemAtendimento)` | existente; mantém a referência bidirecional |
| `BigDecimal recalcularValorTotal()` | **novo**; soma `precoPraticado` de todos os itens partindo de `0.00`, normaliza para escala 2 (`RoundingMode.UNNECESSARY`), atribui a `valorTotal` e retorna o valor. Lista vazia ⇒ `0.00`. Sem arredondamento intermediário. |

**Invariante**: após `criar`, `valorTotal.compareTo(Σ itens.precoPraticado) == 0` e `valorTotal.scale() == 2`.

### 1.2 `ItemAtendimento` (`agenda/entity/ItemAtendimento.java`) — atualizada (somente comportamento)

| Campo | Tipo Java | Coluna | Regras |
|---|---|---|---|
| `id` | `Long` | `id` (identity) | gerado |
| `atendimento` | `Atendimento` (LAZY) | `atendimento_id` | pai; definido por `adicionarItem` |
| `servico` | `Servico` (LAZY) | `servico_id` | ativo e próprio na criação; mantido para leitura histórica mesmo se inativado depois |
| `precoPraticado` | `BigDecimal` | `preco_praticado NUMERIC(10,2)` | `@NotNull`, `@PositiveOrZero`, `@Digits(8,2)`; **fotografia** independente de `Servico.precoPadrao` |

**Nova fábrica de domínio**:

| Método | Contrato |
|---|---|
| `static ItemAtendimento registrar(Servico servico, BigDecimal precoInformado)` | **novo**; `servico` obrigatório. Preço = `precoInformado` se não nulo, senão `servico.getPrecoPadrao()`; normaliza para escala 2 (`UNNECESSARY`). Retorna item sem `atendimento` (vinculado depois por `adicionarItem`). Não altera `servico`. |

**Invariante de desacoplamento**: nenhum getter/derivação lê `servico.precoPadrao` após o registro; alterações posteriores em `Servico` (preço, nome, `ativo`) não afetam `precoPraticado`.

### 1.3 `Servico` (`catalogo/entity/Servico.java`) — inalterada, somente leitura

Fornece `id`, `categoria`, `nomeVariacao`, `precoPadrao` (fonte da fotografia) e `ativo`. Consultada exclusivamente via `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId)`.

---

## 2. DTOs (`agenda/dto`)

### 2.1 `ItemAtendimentoRequest` — atualizado

```text
record ItemAtendimentoRequest(
    @NotNull                         Long       servicoId,
    @PositiveOrZero @Digits(8,2)     BigDecimal precoPraticado   // opcional (null ⇒ preço do catálogo)
)
+ construtor de conveniência ItemAtendimentoRequest(Long servicoId)  // delega com precoPraticado = null
```

Mensagens de validação (pt-BR): `"Preço praticado não pode ser negativo."` e `"Preço praticado deve ter no máximo 8 dígitos inteiros e 2 casas decimais."`

### 2.2 `AtendimentoRequest` — inalterado

`clienteId` (`@NotNull`), `dataHora` (`@NotNull`), `servicos` (`@NotEmpty`, elementos `@NotNull @Valid`). Não possui `valorTotal`, `status` nem `usuarioId` — quaisquer valores enviados são ignorados.

### 2.3 Respostas — inalteradas

- `AtendimentoResponse`: `id`, `dataHora`, `status`, `valorTotal` (calculado), `anotacoesTecnicas`, `cliente` (`ClienteResumoResponse`), `itens`.
- `ItemAtendimentoResponse`: `id`, `servicoId`, `categoria`, `nomeVariacao`, `precoPraticado` (lido do item, nunca do catálogo).

Ver [contracts/atendimentos-api.yaml](./contracts/atendimentos-api.yaml).

---

## 3. Fluxo de `AtendimentoService.criar` (atualizado)

```mermaid
flowchart TD
    A["POST /atendimentos (DTO validado)"] --> B["usuarioId via AuthenticatedUserProvider"]
    B --> C{"Cliente ativa e própria?"}
    C -- não --> X["404 DomainResourceNotFoundException (nada gravado)"]
    C -- sim --> D["Para cada item: serviço ativo e próprio? (cache por servicoId)"]
    D -- algum falha --> X
    D -- todos ok --> E["ItemAtendimento.registrar(servico, precoInformado)"]
    E --> F["atendimento.adicionarItem(item)"]
    F --> G["atendimento.recalcularValorTotal()"]
    G --> H["atendimentoRepository.save (cascata: atendimento + itens)"]
    H --> I["201 AtendimentoResponse"]
```

- Transação: `@Transactional` (leitura-escrita); toda validação ocorre antes do único `save` (fail-fast). Qualquer `RuntimeException` ⇒ rollback.
- `listar` e `buscarPorId`: inalterados; leem `precoPraticado`/`valorTotal` persistidos.

---

## 4. Regras de Validação ⇄ Requisitos

| Regra | Origem | Resposta |
|---|---|---|
| `servicos` ausente/vazio, elemento nulo, `servicoId` nulo | FR-010 | 400 (`fieldErrors`) |
| `precoPraticado` < 0, > 8 dígitos inteiros, > 2 casas | FR-005 | 400 (`servicos[i].precoPraticado`) |
| `precoPraticado` não numérico / JSON malformado | FR-014 | 400 |
| Serviço inexistente, inativo ou de outra profissional (em qualquer posição) | FR-011, FR-002 | 404 uniforme, zero gravações |
| `valorTotal`/`status`/`usuarioId` no corpo | FR-008, FR-012 | ignorados |
| Sem JWT válido | FR-012 | 401 |

## 5. Transições de Estado

Nenhuma nova transição. Atendimentos continuam nascendo `AGENDADO`; itens e total são imutáveis pelas operações deste card (FR-015).
