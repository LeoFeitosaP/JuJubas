# Quickstart de Validação: Consulta de Retornos Pendentes (Alertas de Recorrência)

**Feature**: `010-retornos-pendentes-recorrencia` | **Card**: `[S4-01]` | **Data**: `2026-12-24` | **Plano**: [plan.md](./plan.md)

Guia de cenários executáveis para comprovar, após a implementação, a elegibilidade de retornos pendentes, a exclusão de falsos positivos, a consolidação sem duplicatas por cliente, a ordenação por atraso, o isolamento estrito entre cabeleireiras e a atualização da collection Postman.

## Referências

- [Especificação](./spec.md) · [Pesquisa](./research.md) · [Modelo de Dados e Queries](./data-model.md) · [Contrato OpenAPI](./contracts/retornos-pendentes-api.yaml)

---

## Pré-requisitos

1. Java 21+ no `PATH`.
2. `backend/.env` (não versionado) configurado conforme `backend/.env.example` (`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, …).
3. PostgreSQL com migrations `V1`..`V3` aplicadas — **nenhuma nova migration** neste card.

---

## Cenário 1 — Suíte Automatizada

**Comando** (em `backend/`):

```powershell
.\mvnw.cmd test
```

**Execução focada opcional**:

```powershell
.\mvnw.cmd test "-Dtest=com.br.lfp.jujubas.agenda.**.*Test"
```

**Resultado esperado**: código de saída `0`, zero falhas/erros, incluindo:

| Suíte (espelhando `agenda`) | Comprova |
|---|---|
| `agenda/repository/RetornoPendenteQueryContractTest` | Inspeção da `@Query` garantindo projeção `RetornoPendenteCandidato`, filtros `usuario.id = :usuarioId` em `a`, `c`, `s` e `futuro`, `c.ativo = true`, `a.status = :statusConcluido`, `s.diasRecorrencia IS NOT NULL`, `s.diasRecorrencia > 0`, `NOT EXISTS` com `futuro.status = :statusAgendado` e `futuro.dataHora >= :inicioDeHoje`, e `ORDER BY a.dataHora DESC, a.id DESC` |
| `agenda/service/RetornoPendenteServiceTest` | `@Transactional(readOnly = true)`, cálculo com `Clock.fixed`, fronteira vencendo hoje (`diasEmAtraso = 0`), exclusão de vencimento futuro (`> hoje`), repetição recente do mesmo serviço substituindo conclusão antiga, consolidação sem duplicata por cliente com desempate determinístico, ordenação final decrescente por atraso, lista vazia e uso de `AuthenticatedUserProvider` |
| `agenda/controller/RetornoPendenteContractTest` | `GET /retornos-pendentes` com `SecurityConfig` e `JwtService` reais: `200 OK` populado e `[]`, contrato JSON completo (sem entidades JPA), isolamento A vs B, e `401 Unauthorized` (token ausente, malformado, adulterado e expirado) sem consultar repositório |
| Suítes existentes (`auth`, `cliente`, `catalogo`, `agenda` Semana 3) | Continuam verdes sem regressão |

---

## Cenário 2 — Inicialização com `ddl-auto=validate`

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado esperado**: Flyway sem pendências (`V1`..`V3`), `Started JujubasApplication`, zero erros de validação de schema ou dependência circular entre beans.

---

## Cenário 3 — Verificação Ponta a Ponta HTTP

Com a aplicação rodando e tokens `Bearer` válidos da Cabeleireira A (`tokenA`) e da Cabeleireira B (`tokenB`):

| # | Cenário preparado / Requisição | Resultado esperado |
|---|---|---|
| 3.1 | Cliente ativa `A1` com serviço `diasRecorrencia = 30` concluído há 45 dias e sem agendamento futuro; `GET /retornos-pendentes` (`tokenA`) | `200 OK`; `A1` presente com `diasEmAtraso = 15`, dados de cliente, serviço e datas exatas |
| 3.2 | Cliente ativa `A2` com serviço `diasRecorrencia = 30` concluído há exatamente 30 dias e sem agendamento futuro; `GET /retornos-pendentes` (`tokenA`) | `200 OK`; `A2` presente com `diasEmAtraso = 0`, posicionada após `A1` |
| 3.3 | Cliente ativa `A3` com serviço concluído vencido **e** novo atendimento `AGENDADO` para hoje ou data futura | `A3` **ausente** na lista |
| 3.4 | Cliente ativa `A4` com atendimento apenas `AGENDADO` ou `CANCELADO` | `A4` **ausente** na lista |
| 3.5 | Cliente ativa `A5` com atendimento `CONCLUIDO` apenas de serviço sem `diasRecorrencia` | `A5` **ausente** na lista |
| 3.6 | Cliente ativa `A6` que repetiu o mesmo serviço recorrente (um antigo vencido e um recente dentro do prazo) | `A6` **ausente** na lista |
| 3.7 | Cliente ativa `A7` com dois serviços recorrentes vencidos e sem agendamento futuro | `A7` aparece **uma única vez**, com o serviço mais urgente |
| 3.8 | Cliente `A8` inativada logicamente após atendimento recorrente vencido | `A8` **ausente** na lista |
| 3.9 | Cabeleireira B possui clientes em atraso (`B1`); `GET /retornos-pendentes` (`tokenA`) e `GET /retornos-pendentes` (`tokenB`) | Cada profissional recebe exclusivamente suas próprias clientes (zero vazamento) |
| 3.10 | Profissional sem clientes elegíveis executa `GET /retornos-pendentes` | `200 OK` com `[]` |
| 3.11 | `GET /retornos-pendentes` sem `Authorization` ou com token inválido/expirado | `401 Unauthorized` com `ApiErrorResponse` |

Exemplos completos de payloads e respostas: ver [contracts/retornos-pendentes-api.yaml](./contracts/retornos-pendentes-api.yaml).

---

## Cenário 4 — Collection Postman Versionada

1. Importe `backend/docs/postman/software-da-juju.postman_collection.json` e `backend/docs/postman/software-da-juju-local.postman_environment.json`.
2. Execute as pastas de autenticação/preparação para preencher `{{tokenA}}` e `{{tokenB}}`.
3. Execute a nova pasta **`08 - Retornos Pendentes (Alertas de Recorrência)`**:
   - Requisição autenticada com `{{tokenA}}` retorna `200 OK` com lista ordenada e todos os campos esperados.
   - Requisição autenticada com `{{tokenB}}` retorna `200 OK` sem expor clientes de A.
   - Requisições sem header `Authorization` e com token inválido retornam `401 Unauthorized`.
4. Confirme que não há URLs fixas nem credenciais hardcoded (apenas `{{baseUrl}}`, `{{tokenA}}`/`{{token}}`, `{{tokenB}}`).

---

## Critérios de Aceite ⇄ Cenários

| Critério (DoD) | Cenários |
|---|---|
| `data_atendimento + servico.dias_recorrencia <= hoje` sobre atendimentos `CONCLUIDO` | 1, 3.1, 3.2 |
| Exclusão de clientes com agendamento futuro (`AGENDADO`), sem `dias_recorrencia`, cancelados ou repetidos | 1, 3.3–3.6, 3.8 |
| Consolidação sem duplicatas por cliente e ordenação do mais atrasado ao mais recente | 1, 3.1, 3.2, 3.7 |
| DTO com cliente (`nome`, `telefone`), serviço de referência e datas de apoio | 1, 3.1, 3.2 |
| Isolamento de domínio por cabeleireira e proteção JWT (`401`) | 1, 3.9, 3.11, 4 |
| Lista vazia `[]` com `200 OK` e zero `500 Internal Server Error` | 1, 3.10 |
| Collection Postman atualizada sem credenciais hardcoded | 4 |
| Estrutura modular em `backend/` sem dependências circulares | 1, 2 |
