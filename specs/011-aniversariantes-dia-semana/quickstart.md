# Quickstart de Validação: Consulta de Aniversariantes do Dia e da Semana

**Feature**: `011-aniversariantes-dia-semana` | **Card**: `[S4-02]` | **Data**: `2026-12-24` | **Plano**: [plan.md](./plan.md)

Guia de cenários executáveis para comprovar, após a implementação, o filtro por dia e mês (ignorando o ano de nascimento), a visão do dia e da semana com viradas de mês/ano, o tratamento silencioso de `data_nascimento` nula, a validação `400`, o isolamento estrito por cabeleireira e a atualização da collection Postman.

## Referências

- [Especificação](./spec.md) · [Pesquisa](./research.md) · [Modelo de Dados e Query](./data-model.md) · [Contrato OpenAPI](./contracts/aniversariantes-api.yaml)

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
.\mvnw.cmd test "-Dtest=com.br.lfp.jujubas.cliente.**.*Test"
```

**Resultado esperado**: código de saída `0`, zero falhas/erros, incluindo:

| Suíte (espelhando `cliente`) | Comprova |
|---|---|
| `cliente/repository/AniversarianteQueryContractTest` | Inspeção da `@Query` garantindo projeção `AniversarianteCandidato`, `c.usuario.id = :usuarioId`, `c.ativo = true`, `c.dataNascimento IS NOT NULL`, `EXTRACT(MONTH`, `EXTRACT(DAY` e ramificação `:cruzaMes` |
| `cliente/service/AniversarianteServiceTest` | `@Transactional(readOnly = true)`, `Clock.fixed`, default `DIA` quando omitido, parsing case-insensitive, `InvalidAniversariantePeriodoException` para branco/inválido, `SEMANA` (`hoje`..`hoje+6`), virada de mês (28/29/30/31), virada de ano (dezembro antes de janeiro), `29/02` (bissexto e não bissexto), `dataNascimento` nula ignorada, `aniversarioHoje`, `diaAniversario` (`dd/MM`), desempates, lista vazia e uso de `AuthenticatedUserProvider` |
| `cliente/controller/AniversarianteContractTest` | Precedência de `/clientes/aniversariantes` sobre `/clientes/{id}`, `200 OK` (`DIA`, `SEMANA`, omitido e `[]`), DTO limpo sem entidades/campos internos, `400 Bad Request` para `periodo` inválido/em branco (sem trace e sem `500`), `401 Unauthorized` (ausente, malformado, adulterado, expirado) sem consultar repositório e isolamento A vs B |
| Suítes existentes (`auth`, `cliente`, `catalogo`, `agenda`) | Continuam verdes sem regressão |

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
| 3.1 | Clientes ativas `A1` (nascida em 1990) e `A2` (nascida em 2001) com dia/mês igual a hoje; `GET /clientes/aniversariantes?periodo=DIA` (`tokenA`) | `200 OK`; `A1` e `A2` presentes em ordem alfabética, `aniversarioHoje = true`, `diaAniversario = dd/MM`, `telefone` íntegro |
| 3.2 | `GET /clientes/aniversariantes` (sem `periodo`, `tokenA`) | `200 OK`; comportamento idêntico a `periodo=DIA` |
| 3.3 | Cliente ativa `A3` aniversariando em `hoje + 3 dias`; `A4` em `hoje - 1 dia`; `A5` em `hoje + 7 dias`; `GET /clientes/aniversariantes?periodo=SEMANA` (`tokenA`) | `200 OK`; `A1`, `A2` (`aniversarioHoje = true`) seguidas por `A3` (`aniversarioHoje = false`); `A4` e `A5` ausentes |
| 3.4 | Em virada de ano/mês (validado em teste unitário determinístico `Clock.fixed` e em data correspondente), clientes antes e depois da virada | `200 OK`; todas incluídas em ordem cronológica real (`dezembro` antes de `janeiro`) |
| 3.5 | Cliente ativa `A6` sem `data_nascimento` preenchida | Ignorada silenciosamente em `DIA` e `SEMANA`, sem erro `500` |
| 3.6 | Cliente `A7` inativada logicamente com aniversário hoje | `A7` ausente em `DIA` e `SEMANA` |
| 3.7 | Cabeleireira B possui cliente `B1` aniversariando hoje; `GET /clientes/aniversariantes?periodo=SEMANA` (`tokenA` e `tokenB`) | Cada profissional recebe exclusivamente suas próprias clientes (zero vazamento) |
| 3.8 | Profissional sem aniversariantes no período | `200 OK` com `[]` |
| 3.9 | `GET /clientes/aniversariantes?periodo=MES` ou `?periodo=   ` (`tokenA`) | `400 Bad Request` com `ApiErrorResponse` padronizado (sem stack trace) |
| 3.10 | `GET /clientes/aniversariantes?periodo=DIA` sem `Authorization` ou com token inválido/expirado | `401 Unauthorized` com `ApiErrorResponse` |

Exemplos completos de payloads e respostas: ver [contracts/aniversariantes-api.yaml](./contracts/aniversariantes-api.yaml).

---

## Cenário 4 — Collection Postman Versionada

1. Importe `backend/docs/postman/software-da-juju.postman_collection.json` e `backend/docs/postman/software-da-juju-local.postman_environment.json`.
2. Execute as pastas de autenticação/preparação para preencher `{{tokenA}}` e `{{tokenB}}`.
3. Execute a nova pasta **`09 - Aniversariantes (Dia e Semana)`**:
   - Visão do dia (`periodo=DIA`, `{{tokenA}}`) retorna `200 OK`.
   - Visão da semana (`periodo=SEMANA`, `{{tokenA}}`) retorna `200 OK`.
   - Isolamento (`periodo=SEMANA`, `{{tokenB}}`) retorna `200 OK` sem clientes de A.
   - Parâmetro inválido (`periodo=MES`, `{{tokenA}}`) retorna `400 Bad Request`.
   - Sem header `Authorization` retorna `401 Unauthorized`.
4. Confirme que não há URLs fixas nem credenciais hardcoded (apenas `{{baseUrl}}`, `{{tokenA}}`, `{{tokenB}}`).

---

## Critérios de Aceite ⇄ Cenários

| Critério (DoD) | Cenários |
|---|---|
| Filtragem por dia e mês ignorando o ano de nascimento | 1, 3.1, 3.3 |
| Suporte à visão do dia e da semana (incluindo virada de mês/ano) | 1, 3.1, 3.2, 3.3, 3.4 |
| Clientes sem `data_nascimento` ignoradas sem erro | 1, 3.5 |
| Isolamento de domínio por cabeleireira e proteção JWT (`401`) | 1, 3.7, 3.10, 4 |
| Parâmetro inválido (`400`), lista vazia (`200 []`) e zero `500` | 1, 3.8, 3.9 |
| Collection Postman atualizada sem credenciais hardcoded | 4 |
| Estrutura modular em `backend/` e separação do pacote `cliente` | 1, 2 |
