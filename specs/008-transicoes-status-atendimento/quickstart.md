# Quickstart de Validação: Transições de Status do Atendimento

**Feature**: `008-transicoes-status-atendimento` | **Card**: `[S3-03]` | **Data**: `2026-12-23` | **Plano**: [plan.md](./plan.md)

Guia de cenários executáveis para comprovar, após a implementação, a máquina de estados (`AGENDADO -> CONCLUIDO / CANCELADO`), o registro opcional de `anotacoesTecnicas` na conclusão, a preservação de itens/valores e o isolamento estrito entre cabeleireiras.

## Referências

- [Especificação](./spec.md) · [Pesquisa](./research.md) · [Modelo de Dados](./data-model.md) · [Contrato OpenAPI](./contracts/atendimentos-api.yaml)

---

## Pré-requisitos

1. Java 21+ no `PATH`.
2. `backend/.env` (não versionado) conforme `backend/.env.example` (`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, …).
3. PostgreSQL com migrations `V1`..`V3` aplicadas — **nenhuma nova migration** neste card.

---

## Cenário 1 — Suíte Automatizada

**Comando** (em `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado esperado**: código de saída `0`, zero falhas/erros, incluindo:

| Suíte (espelhando `agenda`) | Comprova |
|---|---|
| `agenda/entity/AtendimentoStatusTransitionDomainTest` | `StatusAtendimento.podeTransitarPara` (matriz 3×3 completa + `null`); `concluir` (texto preenchido com `trim`, espaços/vazio/nulo ⇒ `null`); `cancelar`; todas as transições inválidas lançando `InvalidAtendimentoStatusTransitionException`; preservação de `itens`/`precoPraticado`/`valorTotal` |
| `agenda/service/AtendimentoStatusTransitionServiceTest` | `concluir` e `cancelar` com `@Transactional` não read-only; conclusão após inativação/reajuste no catálogo preservando valores; transições inválidas sem chamar `save`; precedência de `DomainResourceNotFoundException` (inexistente e alheio em `AGENDADO`, `CONCLUIDO`, `CANCELADO`) |
| `agenda/controller/AtendimentoStatusTransitionContractTest` | `PATCH /atendimentos/{id}/concluir` (sem corpo, `{}`, com `anotacoesTecnicas`, espaços em branco); `PATCH /atendimentos/{id}/cancelar`; `409 Conflict` com `ApiErrorResponse`; `404 Not Found` anti-enumeração; `400 Bad Request` (`id` inválido / JSON malformado); `401 Unauthorized` sem JWT válido |
| Suítes `[S3-01]` e `[S3-02]` existentes em `agenda/` | continuam verdes sem alteração |

Execução focada (opcional):

```powershell
.\mvnw.cmd test "-Dtest=com.br.lfp.jujubas.agenda.**.*Test"
```

---

## Cenário 2 — Inicialização com `ddl-auto=validate`

```powershell
.\mvnw.cmd spring-boot:run
```

**Esperado**: Flyway sem pendências (`V1`..`V3`), `Started JujubasApplication`, sem erro de validação de schema.

---

## Cenário 3 — Verificação Ponta a Ponta HTTP

Com a aplicação rodando e tokens `Bearer` da Cabeleireira A e da Cabeleireira B (`POST /auth/login`):
- Crie 3 atendimentos `AGENDADO` para A (`idA1`, `idA2`, `idA3`), cada um com itens e `valorTotal` conhecido.
- Crie 1 atendimento `AGENDADO` para B (`idB1`).

| # | Requisição | Resultado esperado |
|---|---|---|
| 3.1 | `PATCH /atendimentos/{idA1}/concluir` (sem corpo, token A) | `200`; `status = CONCLUIDO`, `anotacoesTecnicas = null`; `itens`/`precoPraticado`/`valorTotal` inalterados |
| 3.2 | `PATCH /atendimentos/{idA2}/concluir` com `{"anotacoesTecnicas":"  Fórmula 7.1 + OX 20vol  "}` (token A) | `200`; `status = CONCLUIDO`, `anotacoesTecnicas = "Fórmula 7.1 + OX 20vol"`; `itens`/`valorTotal` inalterados |
| 3.3 | `PATCH /atendimentos/{idA3}/cancelar` (token A) | `200`; `status = CANCELADO`; `itens`/`precoPraticado`/`valorTotal` inalterados |
| 3.4 | `PATCH /atendimentos/{idA1}/cancelar` (token A) | `409 Conflict` com `ApiErrorResponse`; `GET /atendimentos/{idA1}` continua `CONCLUIDO` |
| 3.5 | `PATCH /atendimentos/{idA2}/concluir` com `{"anotacoesTecnicas":"Sobrescrever"}` (token A) | `409 Conflict`; `anotacoesTecnicas` original de `idA2` permanece intacta |
| 3.6 | `PATCH /atendimentos/{idA3}/concluir` e `PATCH /atendimentos/{idA3}/cancelar` (token A) | `409 Conflict`; `idA3` continua `CANCELADO` |
| 3.7 | `PATCH /atendimentos/{idB1}/concluir` e `/cancelar` (token A) | `404 Not Found` uniforme (mesmo se `idB1` já estiver `CONCLUIDO` ou `CANCELADO`) |
| 3.8 | `PATCH /atendimentos/999999/concluir` e `/cancelar` (token A) | `404 Not Found` com mesma mensagem padronizada de 3.7 |
| 3.9 | `PATCH /atendimentos/abc/concluir` e `PATCH /atendimentos/{idA1}/concluir` com JSON malformado (token A) | `400 Bad Request` |
| 3.10 | Qualquer rota acima sem `Authorization` ou com token inválido | `401 Unauthorized` |

Exemplos de payloads e respostas: ver [contracts/atendimentos-api.yaml](./contracts/atendimentos-api.yaml).

---

## Critérios de Aceite ⇄ Cenários

| Critério (DoD) | Cenários |
|---|---|
| `PATCH /atendimentos/{id}/concluir` transita `AGENDADO -> CONCLUIDO` (`200 OK`) com `anotacoesTecnicas` opcional | 1, 3.1, 3.2 |
| `PATCH /atendimentos/{id}/cancelar` transita `AGENDADO -> CANCELADO` (`200 OK`) | 1, 3.3 |
| Transições inválidas bloqueadas com `409 Conflict` e mensagem padronizada | 1, 3.4–3.6 |
| Isolamento estrito entre cabeleireiras (anti-enumeração `404`) | 1, 3.7, 3.8 |
| Preservação integral de `itens`, `precoPraticado` e `valorTotal` | 1, 3.1–3.5 |
| Estrutura modular de `backend/` e testes espelhados em `agenda/` | revisão do diff em `agenda/{entity,service,controller,dto,exception}` |
