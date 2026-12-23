# Quickstart de Validação: Ficha Técnica e Histórico Cronológico por Cliente

**Feature**: `009-ficha-tecnica-historico-cliente` | **Card**: `[S3-04]` | **Data**: `2026-12-23` | **Plano**: [plan.md](./plan.md)

Guia de cenários executáveis para comprovar, após a implementação, o registro/edição/limpeza de `anotacoesTecnicas`, a compatibilidade com a conclusão (`[S3-03]`), a consulta do histórico cronológico completo por cliente (com carregamento consolidado anti-`N+1` e filtros opcionais) e o isolamento estrito entre cabeleireiras.

## Referências

- [Especificação](./spec.md) · [Pesquisa](./research.md) · [Modelo de Dados](./data-model.md) · [Contrato OpenAPI](./contracts/ficha-tecnica-api.yaml)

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
| `agenda/entity/AtendimentoFichaTecnicaDomainTest` | `atualizarAnotacoesTecnicas` (texto simples, longo com múltiplas linhas/acentos/proporções, `trim`, `null`/vazio/espaços ⇒ `null`); edição em `AGENDADO`/`CONCLUIDO`/`CANCELADO` preservando `status`/`dataHora`/`cliente`/`itens`/`precoPraticado`/`valorTotal`; `concluir(null)` preservando anotações pré-existentes vs `concluir(texto)`/`concluir("   ")` |
| `agenda/service/AtendimentoFichaTecnicaServiceTest` | `@Transactional` read-write em `atualizarAnotacoesTecnicas` e `@Transactional(readOnly = true)` em `listarHistoricoPorCliente`; seleção correta das 4 queries consolidadas; cliente sem atendimentos ⇒ `[]`; cliente inativada logicamente consultável; isolamento/defesa em profundidade (`findByIdAndUsuarioId` antes de consultar atendimentos; `404` anti-enumeração) |
| `agenda/repository/AtendimentoHistoricoQueryContractTest` | Inspeção dos 4 métodos `@Query` garantindo `DISTINCT`, `LEFT JOIN FETCH a.itens`, `LEFT JOIN FETCH i.servico`, `a.usuario.id = :usuarioId`, `a.cliente.id = :clienteId`, filtro de anotações preenchidas, filtro de `status` e `ORDER BY a.dataHora DESC, a.id DESC` |
| `agenda/controller/AtendimentoFichaTecnicaContractTest` | `PATCH /atendimentos/{id}/anotacoes-tecnicas` (`200`, `400`, `401`, `404`, `415`) e `GET /clientes/{clienteId}/historico` (`200` preenchido e `[]`, filtros `status`/`apenasComAnotacoes`/combinados, `400`, `401`, `404`) com JWT real |
| Suítes existentes `[S3-01]`, `[S3-02]`, `[S3-03]` e `cliente/` | continuam verdes sem alteração |

Execução focada (opcional):

```powershell
.\mvnw.cmd test "-Dtest=com.br.lfp.jujubas.agenda.**.*Test"
```

---

## Cenário 2 — Inicialização com `ddl-auto=validate`

```powershell
.\mvnw.cmd spring-boot:run
```

**Esperado**: Flyway sem pendências (`V1`..`V3`), `Started JujubasApplication`, sem erro de validação de schema nem dependência circular de beans.

---

## Cenário 3 — Verificação Ponta a Ponta HTTP

Com a aplicação rodando e tokens `Bearer` da Cabeleireira A e da Cabeleireira B (`POST /auth/login`):
- Crie duas clientes para A (`clienteA1`, `clienteA2` sem atendimentos) e uma cliente para B (`clienteB1`).
- Crie 3 atendimentos para `clienteA1` em datas distintas (`idA1` mais antigo `CONCLUIDO`, `idA2` intermediário `CANCELADO`, `idA3` mais recente `AGENDADO`) com itens e `precoPraticado` conhecidos.
- Crie 1 atendimento para `clienteB1` (`idB1`).

| # | Requisição | Resultado esperado |
|---|---|---|
| 3.1 | `PATCH /atendimentos/{idA3}/anotacoes-tecnicas` com texto longo multilinha (token A) | `200`; `anotacoesTecnicas` gravada sem truncamento (com `trim`); `status`, `itens`, `precoPraticado` e `valorTotal` intactos |
| 3.2 | `PATCH /atendimentos/{idA3}/concluir` (sem corpo, token A) | `200`; `status = CONCLUIDO` e `anotacoesTecnicas` pré-existente **preservada** |
| 3.3 | `PATCH /atendimentos/{idA1}/anotacoes-tecnicas` com nova fórmula pós-conclusão (token A) | `200`; texto atualizado; `status = CONCLUIDO`, `itens` e `valorTotal` preservados |
| 3.4 | `PATCH /atendimentos/{idA2}/anotacoes-tecnicas` com `{"anotacoesTecnicas": "   "}` ou `null` (token A) | `200`; `anotacoesTecnicas = null`; demais campos preservados |
| 3.5 | `GET /clientes/{clienteA1}/historico` (token A) | `200`; lista ordenada `idA3`, `idA2`, `idA1` (`dataHora DESC, id DESC`), com `status`, `valorTotal`, `anotacoesTecnicas` e `itens` (`categoria`, `nomeVariacao`, `precoPraticado`) |
| 3.6 | `GET /clientes/{clienteA1}/historico?status=CONCLUIDO` (token A) | `200`; apenas `idA3` e `idA1` em ordem decrescente |
| 3.7 | `GET /clientes/{clienteA1}/historico?apenasComAnotacoes=true` (token A) | `200`; apenas atendimentos com `anotacoesTecnicas` preenchida |
| 3.8 | `GET /clientes/{clienteA1}/historico?status=CONCLUIDO&apenasComAnotacoes=true` (token A) | `200`; interseção dos filtros em ordem decrescente |
| 3.9 | `GET /clientes/{clienteA2}/historico` (token A) | `200` com `[]` |
| 3.10 | Inative `clienteA1` (`DELETE /clientes/{clienteA1}`) e repita `GET /clientes/{clienteA1}/historico` (token A) | `200`; histórico continua acessível integralmente |
| 3.11 | `PATCH /atendimentos/{idB1}/anotacoes-tecnicas` e `GET /clientes/{clienteB1}/historico` (token A) | `404 Not Found` uniforme (anti-enumeração), idêntico a IDs inexistentes `999999` |
| 3.12 | `GET /clientes/abc/historico`, `GET /clientes/{clienteA1}/historico?status=INVALIDO`, `GET /clientes/{clienteA1}/historico?apenasComAnotacoes=talvez` e `PATCH /atendimentos/{idA1}/anotacoes-tecnicas` com JSON malformado (token A) | `400 Bad Request` padronizado (`ApiErrorResponse`) |
| 3.13 | Qualquer rota acima sem `Authorization` ou com token inválido/expirado | `401 Unauthorized` |

Exemplos completos de payloads e respostas: ver [contracts/ficha-tecnica-api.yaml](./contracts/ficha-tecnica-api.yaml).

---

## Critérios de Aceite ⇄ Cenários

| Critério (DoD) | Cenários |
|---|---|
| Registrar e atualizar `anotacoes_tecnicas` (texto longo) em atendimento próprio | 1, 3.1, 3.3, 3.4 |
| Compatibilidade com `PATCH /atendimentos/{id}/concluir` preservando anotações omitidas | 1, 3.2 |
| Histórico cronológico decrescente com serviços, `preco_praticado`, `valor_total` e `anotacoes_tecnicas` | 1, 3.5 |
| Filtros opcionais por `status` e `apenasComAnotacoes` | 1, 3.6–3.8 |
| Cliente sem atendimentos retorna `200 OK` com `[]`; cliente inativada mantém histórico | 1, 3.9, 3.10 |
| Isolamento estrito de domínio (anti-enumeração `404`) em escrita e leitura | 1, 3.11 |
| Consultas consolidadas anti-`N+1` e zero dependências circulares entre `agenda` e `cliente` | 1 (`AtendimentoHistoricoQueryContractTest`), 2 |
| Respostas via DTOs sem expor entidades JPA e zero `500 Internal Server Error` | 1, 3.1–3.13 |
