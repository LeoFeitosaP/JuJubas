# Data Model: Ficha Técnica e Histórico Cronológico por Cliente

**Feature**: `009-ficha-tecnica-historico-cliente` | **Card**: `[S3-04]` | **Date**: `2026-12-23`

Descreve as evoluções de domínio na entidade `Atendimento`, os DTOs de entrada e saída, as consultas JPQL consolidadas anti-`N+1` no `AtendimentoRepository`, os fluxos transacionais no `AtendimentoService`, o mapeamento HTTP de erros e o grafo acíclico de dependências entre módulos. **Nenhuma alteração de schema / migration Flyway** é necessária (`V1__criar_tabelas_iniciais.sql` já define `atendimento.anotacoes_tecnicas TEXT`).

---

## 1. Entidade `Atendimento` (`agenda.entity`)

### Campos relevantes (schema `V1` inalterado)

| Campo | Coluna | Tipo | Comportamento em `[S3-04]` |
|---|---|---|---|
| `id` | `id` | `Long` (`BIGINT`) | Identificador do atendimento; critério secundário de desempate (`id DESC`) no histórico |
| `usuario` | `usuario_id` | `Usuario` (LAZY) | Fronteira estrita de isolamento em escrita e leitura |
| `cliente` | `cliente_id` | `Cliente` (LAZY) | Vínculo imutável; histórico consultável mesmo se `cliente.ativo == false` |
| `dataHora` | `data_hora` | `LocalDateTime` | Critério primário de ordenação (`data_hora DESC`) no histórico |
| `status` | `status` | `StatusAtendimento` (`VARCHAR(50)`) | Preservado na edição de anotações; filtro opcional no histórico |
| `valorTotal` | `valor_total` | `BigDecimal` (`NUMERIC(10,2)`) | Preservado integralmente (não recalculado) |
| `anotacoesTecnicas` | `anotacoes_tecnicas` | `String` (`TEXT`) | Suporta textos longos com múltiplas linhas e caracteres especiais; editável via operação dedicada e opcionalmente na conclusão |
| `itens` | `item_atendimento` | `List<ItemAtendimento>` | Preservados integralmente com seus `precoPraticado` e dados do `Servico` |

### Métodos de domínio adicionados / refinados

- **`private static String normalizarAnotacoesTecnicas(String anotacoesTecnicas)`**:
  - Se `anotacoesTecnicas != null && !anotacoesTecnicas.isBlank()`, retorna `anotacoesTecnicas.trim()`.
  - Caso contrário, retorna `null`.
- **`public void atualizarAnotacoesTecnicas(String anotacoesTecnicas)`** *(novo)*:
  1. Atribui `this.anotacoesTecnicas = normalizarAnotacoesTecnicas(anotacoesTecnicas)`.
  2. Permitido em qualquer situação (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) do próprio domínio.
  3. Não modifica `status`, `dataHora`, `cliente`, `usuario`, `itens`, `precoPraticado` nem `valorTotal`.
- **`public void concluir(String anotacoesTecnicas)`** *(refinado para compatibilidade com `[S3-03]` e `[S3-04]`)*:
  1. Valida `validarTransicaoPara(StatusAtendimento.CONCLUIDO)` (mantém `409 Conflict` se já finalizado).
  2. Define `this.status = StatusAtendimento.CONCLUIDO`.
  3. Se `anotacoesTecnicas != null`, atribui `this.anotacoesTecnicas = normalizarAnotacoesTecnicas(anotacoesTecnicas)`.
  4. Se `anotacoesTecnicas == null` (corpo ausente ou `{}`), **preserva** o valor pré-existente de `this.anotacoesTecnicas`.
  5. Não modifica `dataHora`, `cliente`, `usuario`, `itens`, `precoPraticado` nem `valorTotal`.

---

## 2. Matriz de Normalização e Intenção Semântica

| Operação | Entrada | Valor final em `anotacoes_tecnicas` |
|---|---|---|
| `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `{"anotacoesTecnicas": "  7.1 + OX 20vol (1:1.5)\nPausa: 35 min  "}` | `"7.1 + OX 20vol (1:1.5)\nPausa: 35 min"` |
| `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `{"anotacoesTecnicas": null}` | `null` (limpa explicitamente) |
| `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `{"anotacoesTecnicas": ""}` | `null` (limpa explicitamente) |
| `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `{"anotacoesTecnicas": "   \t\n  "}` | `null` (limpa explicitamente) |
| `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `{}` (`anotacoesTecnicas == null`) | `null` (limpa explicitamente) |
| `PATCH /atendimentos/{id}/concluir` | sem corpo ou `{}` (`anotacoesTecnicas == null`) | **Preserva** valor pré-existente (mantém `null` se não havia) |
| `PATCH /atendimentos/{id}/concluir` | `{"anotacoesTecnicas": ""}` ou `"   "` | `null` (limpeza explícita) |
| `PATCH /atendimentos/{id}/concluir` | `{"anotacoesTecnicas": "  Fórmula final  "}` | `"Fórmula final"` |
| `PATCH /atendimentos/{id}/concluir` (atendimento já `CONCLUIDO`/`CANCELADO`) | qualquer | **Inalterado** (`409 Conflict` antes do `save`) |

---

## 3. DTOs (`agenda.dto`)

### Novo DTO de entrada: `AtualizarAnotacoesTecnicasRequest`

```java
public record AtualizarAnotacoesTecnicasRequest(String anotacoesTecnicas) {
}
```

- Corpo JSON obrigatório no controller (`@RequestBody @Valid AtualizarAnotacoesTecnicasRequest request`).
- Sem limite `@Size` arbitrário (compatível com a coluna `TEXT`).

### Novo DTO de saída: `HistoricoAtendimentoClienteResponse`

```java
public record HistoricoAtendimentoClienteResponse(
        Long id,
        LocalDateTime dataHora,
        StatusAtendimento status,
        BigDecimal valorTotal,
        String anotacoesTecnicas,
        List<ItemAtendimentoResponse> itens) {

    public static HistoricoAtendimentoClienteResponse from(Atendimento atendimento) {
        // itens ordenados deterministicamente por ItemAtendimento::getId ASC (nulls last)
        // reutilizando ItemAtendimentoResponse::from
    }
}
```

- Cada `ItemAtendimentoResponse` (existente, inalterado) expõe: `id`, `servicoId`, `categoria`, `nomeVariacao`, `precoPraticado`.
- Nenhuma entidade JPA é exposta; dados de `usuario` (proprietária) nunca são expostos.
- `AtendimentoResponse` (existente, inalterado) é reutilizado como saída de `PATCH /atendimentos/{id}/anotacoes-tecnicas`.

---

## 4. Consultas Consolidadas Anti-`N+1` (`agenda.repository.AtendimentoRepository`)

Quatro queries JPQL fortemente tipadas (evitando bind de enum nulo no PostgreSQL), todas em **única consulta SQL** com `DISTINCT` + `LEFT JOIN FETCH`, filtro de defesa em profundidade por `a.usuario.id = :usuarioId` e ordenação cronológica decrescente determinística (`ORDER BY a.dataHora DESC, a.id DESC`):

| Método | Filtros adicionais | Uso |
|---|---|---|
| `findHistoricoWithItensByClienteIdAndUsuarioId(clienteId, usuarioId)` | *(nenhum)* | Padrão: histórico completo da cliente |
| `findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(clienteId, usuarioId, status)` | `AND a.status = :status` | Filtro por situação |
| `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(clienteId, usuarioId)` | `AND a.anotacoesTecnicas IS NOT NULL AND TRIM(a.anotacoesTecnicas) <> ''` | Apenas atendimentos com anotações técnicas |
| `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(clienteId, usuarioId, status)` | `AND a.status = :status AND a.anotacoesTecnicas IS NOT NULL AND TRIM(a.anotacoesTecnicas) <> ''` | Ambos os filtros combinados |

Estrutura base comum:

```jpql
SELECT DISTINCT a FROM Atendimento a
LEFT JOIN FETCH a.itens i
LEFT JOIN FETCH i.servico
WHERE a.usuario.id = :usuarioId
  AND a.cliente.id = :clienteId
  [filtros opcionais]
ORDER BY a.dataHora DESC, a.id DESC
```

---

## 5. Fluxos de Execução no `AtendimentoService` (`agenda.service`)

```text
atualizarAnotacoesTecnicas(Long id, AtualizarAnotacoesTecnicasRequest request):   // @Transactional
  1. usuarioId = authenticatedUserProvider.getCurrentUserId()
  2. atendimento = domainOwnershipGuard.requireOwned(
         atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId),
         "Atendimento")                           // 404 anti-enumeração
  3. atendimento.atualizarAnotacoesTecnicas(request.anotacoesTecnicas())
  4. salvo = atendimentoRepository.save(atendimento)
  5. return AtendimentoResponse.from(salvo)

listarHistoricoPorCliente(Long clienteId, StatusAtendimento status, Boolean apenasComAnotacoes): // @Transactional(readOnly = true)
  1. usuarioId = authenticatedUserProvider.getCurrentUserId()
  2. domainOwnershipGuard.requireOwned(
         clienteRepository.findByIdAndUsuarioId(clienteId, usuarioId),
         "Cliente")                               // 404 anti-enumeração; inclui cliente inativada logicamente
  3. filtrarAnotacoes = Boolean.TRUE.equals(apenasComAnotacoes)
  4. seleciona e executa 1 das 4 queries consolidadas em AtendimentoRepository
     (todas filtradas explicitamente por clienteId E usuarioId — defesa em profundidade)
  5. return atendimentos.stream().map(HistoricoAtendimentoClienteResponse::from).toList()
```

---

## 6. Matriz de Códigos HTTP e Tratamento de Erros

| Cenário | Rota | Código HTTP | Handler / Origem |
|---|---|---|---|
| Anotações registradas, atualizadas ou limpas | `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `200 OK` | `AtendimentoController` (`AtendimentoResponse`) |
| Histórico retornado (com registros ou `[]`) | `GET /clientes/{clienteId}/historico` | `200 OK` | `ClienteHistoricoController` (`List<HistoricoAtendimentoClienteResponse>`) |
| ID inválido (`abc`), `status` desconhecido ou `apenasComAnotacoes` inválido | Ambas | `400 Bad Request` | `AtendimentoExceptionHandler` (`MethodArgumentTypeMismatchException`) |
| Corpo ausente ou JSON malformado | `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `400 Bad Request` | `GlobalSecurityExceptionHandler` (`HttpMessageNotReadableException`) |
| Token JWT ausente, inválido ou expirado | Ambas | `401 Unauthorized` | `RestAuthenticationEntryPoint` |
| Atendimento ou cliente inexistente ou de outra cabeleireira | Ambas | `404 Not Found` | `DomainOwnershipGuard` → `DomainResourceNotFoundException` |
| `Content-Type` não suportado | `PATCH /atendimentos/{id}/anotacoes-tecnicas` | `415 Unsupported Media Type` | `GlobalSecurityExceptionHandler` (`HttpMediaTypeNotSupportedException`) |

`AtendimentoExceptionHandler` passa a declarar `@RestControllerAdvice(assignableTypes = { AtendimentoController.class, ClienteHistoricoController.class })`.

---

## 7. Grafo Acíclico de Dependências entre Módulos

```mermaid
flowchart LR
    auth["auth (Usuario, JWT, DomainOwnershipGuard)"]
    cliente["cliente (Cliente, ClienteController, ClienteRepository)"]
    catalogo["catalogo (Servico, ServicoRepository)"]
    agenda["agenda (Atendimento, AtendimentoController, ClienteHistoricoController, AtendimentoService, AtendimentoRepository)"]

    cliente --> auth
    catalogo --> auth
    agenda --> auth
    agenda --> cliente
    agenda --> catalogo
```

- **Zero dependências circulares**: `cliente` nunca importa classes de `agenda`.
- `ClienteHistoricoController` reside em `agenda.controller` e expõe `GET /clientes/{clienteId}/historico` sem conflito de rota com `GET /clientes/{id}` em `ClienteController`.
