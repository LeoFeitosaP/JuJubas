# Quickstart de Validação: Itens de Atendimento com Preço Praticado e Valor Total Automático

**Feature**: `007-itens-atendimento-preco-praticado` | **Card**: `[S3-02]` | **Data**: 2026-12-23 | **Plano**: [plan.md](./plan.md)

Guia de cenários executáveis para comprovar, após a implementação, a vinculação atômica de múltiplos itens, a fotografia de `precoPraticado`, o cálculo de `valorTotal` no servidor e o isolamento entre cabeleireiras.

## Referências

- [Especificação](./spec.md) · [Pesquisa](./research.md) · [Modelo de Dados](./data-model.md) · [Contrato OpenAPI](./contracts/atendimentos-api.yaml)

---

## Pré-requisitos

1. Java 21+ no `PATH`.
2. `backend/.env` (não versionado) conforme `backend/.env.example` (`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, …).
3. PostgreSQL com `V1`..`V3` aplicadas — **nenhuma nova migration** neste card.

---

## Cenário 1 — Suíte Automatizada

**Comando** (em `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado esperado**: código de saída `0`, zero falhas/erros, incluindo:

| Suíte (espelhando `agenda`) | Comprova |
|---|---|
| `agenda/entity/AtendimentoValorTotalDomainTest` | `ItemAtendimento.registrar` usa preço informado ou `precoPadrao`; `recalcularValorTotal` soma exata com centavos (45.50 + 120.00 + 60.25 = 225.75), lista vazia = 0.00, cortesia 0.00 |
| `agenda/service/AtendimentoPrecoPraticadoServiceTest` | múltiplos itens no mesmo `save`; preço específico misto; reajuste de `precoPadrao` após a criação **não** altera item/total (inclusive via `buscarPorId`/`listar`); serviço inválido no 2º/3º item ⇒ `save` nunca chamado; `criar` é `@Transactional` não read-only |
| `agenda/controller/AtendimentoItensPrecoPraticadoContractTest` | `valorTotal` enviado é ignorado; `precoPraticado` negativo/3 casas/excesso de dígitos/não numérico ⇒ `400` com `servicos[i].precoPraticado`; serviço alheio misturado ⇒ `404`; resposta traz `servicoId`, `categoria`, `nomeVariacao`, `precoPraticado` por item |
| Suítes `[S3-01]` existentes em `agenda/` | continuam verdes sem alteração (compatibilidade do `ItemAtendimentoRequest`) |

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

Com a aplicação rodando e um token `Bearer` da Cabeleireira A (`POST /auth/login`), uma cliente ativa (`clienteId=1`) e três serviços próprios ativos: `10` (R$ 80,00), `12` (R$ 120,00), `15` (R$ 45,50).

| # | Requisição | Resultado esperado |
|---|---|---|
| 3.1 | `POST /atendimentos` com `servicos: [{10},{12},{15}]` | `201`; 3 itens com `precoPraticado` 80.00/120.00/45.50; `valorTotal = 245.50` |
| 3.2 | `POST /atendimentos` com `[{10, precoPraticado: 70.00}, {12}, {15, precoPraticado: 0.00}]` | `201`; itens 70.00/120.00/0.00; `valorTotal = 190.00`; `GET /servicos/10` ainda mostra `precoPadrao = 80.00` |
| 3.3 | `POST /atendimentos` com `"valorTotal": 1.00` e `[{10}]` | `201`; `valorTotal = 80.00` |
| 3.4 | `PUT /servicos/10` alterando `precoPadrao` para `95.00`; depois `GET /atendimentos/{id de 3.1}` e `GET /atendimentos` | item do serviço 10 continua `80.00`; `valorTotal` continua `245.50` |
| 3.5 | `POST /atendimentos` com `[{10, precoPraticado: -1}]` / `[{10, precoPraticado: 10.555}]` | `400`; `fieldErrors[0].field = servicos[0].precoPraticado` |
| 3.6 | `POST /atendimentos` com `[{10},{<serviço da Cabeleireira B>}]` | `404` uniforme; `GET /atendimentos` não mostra novo registro (nada gravado) |
| 3.7 | Qualquer requisição acima sem `Authorization` | `401` |

Exemplos de payload: ver `examples` em [contracts/atendimentos-api.yaml](./contracts/atendimentos-api.yaml).

---

## Critérios de Aceite ⇄ Cenários

| Critério (DoD) | Cenários |
|---|---|
| Múltiplos itens na mesma transação atômica | 1 (service), 3.1, 3.6 |
| `precoPraticado` copiado e independente do catálogo | 1 (entity/service), 3.2, 3.4 |
| `valorTotal` = soma exata, calculado no backend | 1 (entity/contract), 3.1–3.3 |
| Teste automatizado de reajuste no catálogo | 1 (`AtendimentoPrecoPraticadoServiceTest`) |
| Ownership + rollback em falha de qualquer item | 1 (service/contract), 3.6 |
| Estrutura modular de `backend/` respeitada | revisão do diff: alterações apenas em `agenda/` (produção e testes) |
