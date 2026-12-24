# Quickstart de Validação: CRUD de Despesas do Salão (`[S4-03]`)

**Feature**: `012-crud-despesas-isolamento` | **Date**: `2026-12-24` | **Contrato**: [despesas-api.yaml](./contracts/despesas-api.yaml) | **Modelo**: [data-model.md](./data-model.md)

Guia executável para validar ponta a ponta o módulo de despesas (`financeiro`) após a implementação das tarefas em `tasks.md`.

---

## 1. Pré-requisitos

- **Java 21+** instalado e disponível no `PATH`.
- **Maven Wrapper** do projeto (`backend/mvnw.cmd` no Windows PowerShell).
- Para execução manual local via servidor/Postman: arquivo `backend/.env` configurado com acesso ao PostgreSQL e segredo JWT (ver `README` / `backend/.env.example`), nunca commitado no repositório.

---

## 2. Validação Automatizada (Suítes do Módulo `financeiro` e Regressão)

Na pasta `backend/`:

```powershell
# 1. Executar apenas as suítes do módulo financeiro
.\mvnw.cmd test -Dtest="com.br.lfp.jujubas.financeiro.**.*Test"

# 2. Executar toda a suíte backend (garante compatibilidade com DomainEntitiesMappingTest e MultiTenantDomainIsolationTest)
.\mvnw.cmd test
```

**Resultado esperado**:
- `BUILD SUCCESS` com `0` falhas e `0` erros.
- `DespesaQueryContractTest`, `DespesaServiceTest` e `DespesaControllerSecurityAndIsolationTest` passando integralmente.
- `DomainEntitiesMappingTest` (incluindo `despesaSemCategoria`) e `MultiTenantDomainIsolationTest` permanecem verdes.

---

## 3. Cenários de Validação Ponta a Ponta (Contrato REST)

Com a aplicação em execução (`.\mvnw.cmd spring-boot:run` em `backend/`), valide os fluxos definidos em [despesas-api.yaml](./contracts/despesas-api.yaml):

| Ordem | Cenário | Chamada | Resultado Esperado |
|---|---|---|---|
| 1 | Criar despesa válida (Cabeleireira A) | `POST /despesas` com `tokenA` e payload válido (`valor: 245.90`) | `201 Created`, header `Location: /despesas/{id}`, corpo `DespesaResponse` sem `usuario`/`usuarioId` |
| 2 | Criar segunda despesa em data/categoria distinta | `POST /despesas` com `tokenA` | `201 Created` |
| 3 | Criar despesa da Cabeleireira B | `POST /despesas` com `tokenB` | `201 Created` |
| 4 | Listar todas (ordenação + isolamento) | `GET /despesas` com `tokenA` | `200 OK`, apenas despesas da Cabeleireira A, ordenadas por `data` decrescente (`id` decrescente em empate) |
| 5 | Filtrar por período (`inicio`/`fim`) | `GET /despesas?inicio=...&fim=...` com `tokenA` | `200 OK`, apenas despesas da Cabeleireira A dentro do intervalo inclusivo |
| 6 | Filtrar por `categoria` (case-insensitive) | `GET /despesas?categoria=  PRODUTOS  ` com `tokenA` | `200 OK`, apenas despesas da categoria correspondente |
| 7 | Filtros combinados | `GET /despesas?inicio=...&fim=...&categoria=...` | `200 OK`, interseção exata dos filtros |
| 8 | Período invertido | `GET /despesas?inicio=2026-12-31&fim=2026-12-01` | `400 Bad Request` (`ApiErrorResponse`) |
| 9 | Detalhar despesa própria | `GET /despesas/{idA}` com `tokenA` | `200 OK`, `DespesaResponse` |
| 10 | Atualizar despesa própria | `PUT /despesas/{idA}` com `tokenA` e novos valores | `200 OK`, dados atualizados com `BigDecimal` em escala 2 |
| 11 | Payload inválido (`valor: 0`, campos vazios) | `POST /despesas` com `tokenA` | `400 Bad Request` (`ApiErrorResponse` com `fieldErrors`) |
| 12 | ID inexistente | `GET /despesas/999999` com `tokenA` | `404 Not Found` (`ApiErrorResponse`) |
| 13 | Isolamento cross-tenant | `GET /despesas/{idB}` com `tokenA` | `404 Not Found` uniforme (sem vazar existência da despesa de B) |
| 14 | Acesso sem JWT válido | `GET /despesas` sem header `Authorization` | `401 Unauthorized` (`ApiErrorResponse`) |
| 15 | Excluir despesa própria | `DELETE /despesas/{idA}` com `tokenA` | `204 No Content` |
| 16 | Confirmar exclusão | `GET /despesas/{idA}` com `tokenA` | `404 Not Found` |

---

## 4. Validação Manual via Collection Postman

1. Importar `backend/docs/postman/software-da-juju.postman_collection.json` e `backend/docs/postman/software-da-juju-local.postman_environment.json` no Postman (ou Insomnia).
2. Selecionar o ambiente **Software da Juju — Ambiente Local (Pronto para Teste)**.
3. Executar a pasta `01 - Auth` (autentica Cabeleireira A em `{{token}}`/`{{tokenA}}` e Cabeleireira B em `{{tokenB}}`).
4. Executar todos os requests em ordem na pasta **`10 - Despesas (Financeiro)`**.
5. Confirmar que todas as assertions passam usando apenas variáveis de ambiente (`{{baseUrl}}`, `{{token}}`, `{{tokenB}}`, `{{despesaId}}`, `{{despesaIdB}}`), sem credenciais hardcoded e sem erros `500`.
