# Quickstart de Validação: Resumo Financeiro por Período (`[S4-04]`)

**Feature**: `013-resumo-financeiro-periodo` | **Date**: `2026-12-24` | **Contrato**: [resumo-financeiro-api.yaml](./contracts/resumo-financeiro-api.yaml) | **Modelo**: [data-model.md](./data-model.md)

Guia executável para validar ponta a ponta o endpoint de resumo financeiro (`GET /financeiro/resumo`) após a implementação das tarefas em `tasks.md`.

---

## 1. Pré-requisitos

- **Java 21+** instalado e disponível no `PATH`.
- **Maven Wrapper** do projeto (`backend/mvnw.cmd` no Windows PowerShell).
- Para execução manual local via servidor/Postman: arquivo `backend/.env` configurado com acesso ao PostgreSQL e segredo JWT, nunca commitado no repositório.

---

## 2. Validação Automatizada (Suítes do Módulo `financeiro` e Regressão)

Na pasta `backend/`:

```powershell
# 1. Executar as suítes do módulo financeiro (incluindo [S4-03] e [S4-04])
.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"

# 2. Executar toda a suíte backend (regressão completa de agenda, cliente, catalogo, auth e financeiro)
.\mvnw.cmd test
```

**Resultado esperado**:
- `BUILD SUCCESS` com `0` falhas e `0` erros.
- `ResumoFinanceiroQueryContractTest`, `ResumoFinanceiroServiceTest` e `ResumoFinanceiroControllerSecurityAndIsolationTest` passando integralmente.
- Suítes existentes (`Despesa*Test`, `Atendimento*Test`, `DomainEntitiesMappingTest`, `MultiTenantDomainIsolationTest`) permanecem verdes.

---

## 3. Cenários de Validação Ponta a Ponta (Contrato REST)

Com a aplicação em execução (`.\mvnw.cmd spring-boot:run` em `backend/`), valide os fluxos definidos em [resumo-financeiro-api.yaml](./contracts/resumo-financeiro-api.yaml) e as fórmulas de [data-model.md](./data-model.md):

| Ordem | Cenário | Chamada | Resultado Esperado |
|---|---|---|---|
| 1 | Período válido com atendimentos `CONCLUIDO`, `AGENDADO`, `CANCELADO` e despesas | `GET /financeiro/resumo?dataInicio=2026-12-01&dataFim=2026-12-31` com `token` | `200 OK`; apenas `CONCLUIDO` somado; `valorSalao = 60%`, `valorProfissional = 40%`, `saldoLiquido = valorSalao - totalDespesas` (escala 2, `HALF_UP`) |
| 2 | Consulta sem parâmetros (padrão mês corrente) | `GET /financeiro/resumo` com `token` | `200 OK`; `dataInicio` = 1º dia e `dataFim` = último dia do mês civil atual |
| 3 | Período sem movimentação | `GET /financeiro/resumo?dataInicio=2020-01-01&dataFim=2020-01-31` com `token` | `200 OK`; `quantidadeAtendimentosConcluidos = 0` e todos os valores monetários `0.00` (sem `null`) |
| 4 | Isolamento cross-tenant (Cabeleireira B) | `GET /financeiro/resumo?dataInicio=2026-12-01&dataFim=2026-12-31` com `tokenB` | `200 OK`; reflete apenas atendimentos `CONCLUIDO` e despesas da Cabeleireira B |
| 5 | Intervalo invertido (`dataInicio > dataFim`) | `GET /financeiro/resumo?dataInicio=2026-12-31&dataFim=2026-12-01` com `token` | `400 Bad Request` (`ApiErrorResponse`) |
| 6 | Período incompleto (apenas `dataInicio`) | `GET /financeiro/resumo?dataInicio=2026-12-01` com `token` | `400 Bad Request` (`ApiErrorResponse`) |
| 7 | Data malformada | `GET /financeiro/resumo?dataInicio=data-invalida&dataFim=2026-12-31` com `token` | `400 Bad Request` (`ApiErrorResponse`) |
| 8 | Acesso sem JWT válido | `GET /financeiro/resumo` sem header `Authorization` | `401 Unauthorized` (`ApiErrorResponse`) |

---

## 4. Validação Manual via Collection Postman

1. Importar `backend/docs/postman/software-da-juju.postman_collection.json` e `backend/docs/postman/software-da-juju-local.postman_environment.json` no Postman (ou Insomnia).
2. Selecionar o ambiente local e executar `01 - Auth` (popula `{{token}}`/`{{tokenA}}` e `{{tokenB}}`).
3. Executar os requests na pasta **`11 - Resumo Financeiro (60/40)`** em ordem (após criar atendimentos concluídos e despesas nas pastas `04`, `05` e `10`, se desejar validar com massa real).
4. Confirmar que todas as assertions passam usando apenas variáveis de ambiente (`{{baseUrl}}`, `{{token}}`, `{{tokenB}}`), sem credenciais hardcoded e sem erros `500`.
