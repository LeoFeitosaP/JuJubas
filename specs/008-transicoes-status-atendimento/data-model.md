# Data Model: Transições de Status do Atendimento

**Feature**: `008-transicoes-status-atendimento` | **Card**: `[S3-03]` | **Date**: `2026-12-23`

Descreve o modelo de domínio, a máquina de estados, os contratos de DTO, a exceção de transição inválida e o fluxo transacional do módulo `agenda`. **Nenhuma alteração de schema / migration Flyway** é necessária (`V1` já mapeia `status` com constraint `CHECK` e `anotacoes_tecnicas TEXT`).

---

## 1. Enum `StatusAtendimento` (`agenda.entity`)

Valores existentes em `V1__criar_tabelas_iniciais.sql` e na entidade `Atendimento`:
- `AGENDADO` — estado inicial único na criação (`POST /atendimentos`); único estado que permite transição.
- `CONCLUIDO` — estado final; habilita faturamento (60%/40%), alertas de recorrência e histórico técnico.
- `CANCELADO` — estado final; excluído de faturamento e recorrência.

### Novo método de domínio

```java
public boolean podeTransitarPara(StatusAtendimento destino)
```

Retorna `true` **somente** quando `this == AGENDADO` e `(destino == CONCLUIDO || destino == CANCELADO)`. Se `destino == null`, retorna `false`.

### Matriz Completa de Transições

| Origem \ Destino | `AGENDADO` | `CONCLUIDO` | `CANCELADO` |
|---|---|---|---|
| **`AGENDADO`** | — (não há endpoint) | **PERMITIDA** (`PATCH .../concluir`) | **PERMITIDA** (`PATCH .../cancelar`) |
| **`CONCLUIDO`** | **BLOQUEADA** (`409` / sem rota) | **BLOQUEADA** (`409 Conflict`) | **BLOQUEADA** (`409 Conflict`) |
| **`CANCELADO`** | **BLOQUEADA** (`409` / sem rota) | **BLOQUEADA** (`409 Conflict`) | **BLOQUEADA** (`409 Conflict`) |

---

## 2. Entidade `Atendimento` (`agenda.entity`)

### Campos (inalterados no schema `V1`)

| Campo | Coluna | Tipo | Observação em `[S3-03]` |
|---|---|---|---|
| `id` | `id` | `Long` (`BIGINT`) | Inalterado |
| `usuario` | `usuario_id` | `Usuario` (LAZY) | Fronteira de isolamento obrigatório |
| `cliente` | `cliente_id` | `Cliente` (LAZY) | Preservado (não exige `ativo=true` na transição) |
| `dataHora` | `data_hora` | `LocalDateTime` | Preservado |
| `status` | `status` | `StatusAtendimento` (`VARCHAR(50)`) | Alterado apenas via `concluir()` / `cancelar()` |
| `valorTotal` | `valor_total` | `BigDecimal` (`NUMERIC(10,2)`) | Preservado integralmente (não recalculado) |
| `anotacoesTecnicas` | `anotacoes_tecnicas` | `String` (`TEXT`) | Opcionalmente gravado na conclusão; preservado no cancelamento |
| `itens` | `item_atendimento` | `List<ItemAtendimento>` | Preservados integralmente com seus `precoPraticado` |

### Novos métodos de domínio

- **`public void concluir(String anotacoesTecnicas)`**:
  1. Valida `this.status.podeTransitarPara(StatusAtendimento.CONCLUIDO)`; caso contrário lança `InvalidAtendimentoStatusTransitionException(this.status, StatusAtendimento.CONCLUIDO)`.
  2. Define `this.status = StatusAtendimento.CONCLUIDO`.
  3. Normaliza `anotacoesTecnicas`: se `anotacoesTecnicas != null && !anotacoesTecnicas.isBlank()`, grava `anotacoesTecnicas.trim()`; caso contrário, define `this.anotacoesTecnicas = null` (mantendo consistência quando omitido, nulo ou apenas espaços em branco).
  4. Não modifica `dataHora`, `cliente`, `usuario`, `itens`, `precoPraticado` nem `valorTotal`.
- **`public void cancelar()`**:
  1. Valida `this.status.podeTransitarPara(StatusAtendimento.CANCELADO)`; caso contrário lança `InvalidAtendimentoStatusTransitionException(this.status, StatusAtendimento.CANCELADO)`.
  2. Define `this.status = StatusAtendimento.CANCELADO`.
  3. Não modifica `anotacoesTecnicas`, `dataHora`, `cliente`, `usuario`, `itens`, `precoPraticado` nem `valorTotal`.

*(Nota: o método privado auxiliar `validarTransicaoPara(StatusAtendimento destino)` evita duplicação da checagem entre `concluir` e `cancelar`.)*

---

## 3. DTOs (`agenda.dto`)

### Novo DTO de entrada: `ConcluirAtendimentoRequest`

```java
public record ConcluirAtendimentoRequest(String anotacoesTecnicas) {
}
```

- Corpo inteiro é opcional no controller (`@RequestBody(required = false)`).
- Campo `anotacoesTecnicas` é opcional (`null`, omitido, vazio ou apenas espaços ⇒ normalizado para `null`).
- Texto preenchido ⇒ `trim()` antes de persistir na coluna `anotacoes_tecnicas` (`TEXT`).

### DTO de saída (reutilizado, inalterado): `AtendimentoResponse`

Retorna `id`, `dataHora`, `status` (`CONCLUIDO` ou `CANCELADO`), `valorTotal`, `anotacoesTecnicas`, `cliente` (`ClienteResumoResponse`) e `itens` (`List<ItemAtendimentoResponse>` ordenados por `id` crescente). Nenhuma entidade JPA é exposta.

---

## 4. Exceção de Domínio e Tratamento de Erros (`agenda.exception`)

### Nova exceção: `InvalidAtendimentoStatusTransitionException`

- Estende `RuntimeException`.
- Recebe `(StatusAtendimento statusAtual, StatusAtendimento statusDestino)` e compõe mensagem clara e padronizada em português, sem expor detalhes internos:
  - Ex.: `"Transição de status inválida: não é permitido alterar um atendimento de CONCLUIDO para CANCELADO."`

### Mapeamento em `AtendimentoExceptionHandler`

- Handler `@ExceptionHandler(InvalidAtendimentoStatusTransitionException.class)` retornando:
  - HTTP `409 Conflict`
  - Corpo `ApiErrorResponse.of(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI())`

### Resumo de códigos HTTP nas rotas de transição

| Cenário | Código HTTP | Origem |
|---|---|---|
| Transição válida (`AGENDADO -> CONCLUIDO / CANCELADO`) | `200 OK` | `AtendimentoController` |
| ID inválido (`abc`) ou JSON malformado | `400 Bad Request` | `AtendimentoExceptionHandler` / `GlobalSecurityExceptionHandler` |
| Token JWT ausente, inválido ou expirado | `401 Unauthorized` | `RestAuthenticationEntryPoint` |
| Atendimento inexistente ou pertencente a outra cabeleireira (em qualquer status) | `404 Not Found` | `DomainOwnershipGuard` → `DomainResourceNotFoundException` |
| Transição inválida a partir de `CONCLUIDO` ou `CANCELADO` | `409 Conflict` | `AtendimentoExceptionHandler` ← `InvalidAtendimentoStatusTransitionException` |

---

## 5. Fluxo de Execução no `AtendimentoService` (`agenda.service`)

Ambos os métodos são anotados com `@Transactional` (read-write):

```text
concluir(Long id, ConcluirAtendimentoRequest request):
  1. usuarioId = authenticatedUserProvider.getCurrentUserId()
  2. atendimento = domainOwnershipGuard.requireOwned(
         atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
         "Atendimento")                           // 404 anti-enumeração ANTES da máquina de estados
  3. anotacoes = (request != null) ? request.anotacoesTecnicas() : null
  4. atendimento.concluir(anotacoes)              // 409 se status != AGENDADO
  5. salvo = atendimentoRepository.save(atendimento)
  6. return AtendimentoResponse.from(salvo)

cancelar(Long id):
  1. usuarioId = authenticatedUserProvider.getCurrentUserId()
  2. atendimento = domainOwnershipGuard.requireOwned(
         atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
         "Atendimento")                           // 404 anti-enumeração ANTES da máquina de estados
  3. atendimento.cancelar()                       // 409 se status != AGENDADO
  4. salvo = atendimentoRepository.save(atendimento)
  5. return AtendimentoResponse.from(salvo)
```

---

## 6. Regras de Normalização e Integridade

| Entrada `request` / `anotacoesTecnicas` em `/concluir` | Valor persistido em `anotacoes_tecnicas` |
|---|---|
| Requisição sem corpo (`request == null`) | `null` |
| `{}` (`anotacoesTecnicas == null`) | `null` |
| `{ "anotacoesTecnicas": "" }` | `null` |
| `{ "anotacoesTecnicas": "   \t\n  " }` | `null` |
| `{ "anotacoesTecnicas": "  Fórmula 7.1 + OX 20vol  " }` | `"Fórmula 7.1 + OX 20vol"` |
| Requisição inválida (atendimento já `CONCLUIDO` ou `CANCELADO`) | **Inalterado** (exceção `409` antes do `save`) |
