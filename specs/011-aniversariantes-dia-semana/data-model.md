# Data Model & Query Design: Consulta de Aniversariantes do Dia e da Semana

**Feature**: `011-aniversariantes-dia-semana` | **Card**: `[S4-02]` | **Data**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

Nenhuma tabela ou coluna nova é adicionada ao banco PostgreSQL. As migrations existentes (`V1`..`V3`) permanecem inalteradas com `spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`.

---

## 1. Entidades Existentes Consultadas (Somente Leitura)

| Entidade | Módulo | Tabela | Campos Utilizados na Regra |
|---|---|---|---|
| `Cliente` | `cliente` | `cliente` | `id`, `usuario_id`, `nome`, `telefone`, `data_nascimento` (`DATE`, nullable), `ativo` (`BOOLEAN`) |
| `Usuario` | `auth` | `usuario` | `id` (obtido exclusivamente via `AuthenticatedUserProvider.getCurrentUserId()`) |

**Observações de domínio**:
- `cliente.ativo = true` é obrigatório: clientes inativadas logicamente não aparecem nos alertas proativos de aniversário.
- `cliente.data_nascimento IS NOT NULL` é obrigatório: clientes sem data de nascimento cadastrada são ignoradas silenciosamente sem gerar erro.
- `cliente.observacoes_gerais` não é carregado na projeção para manter a consulta leve.
- O índice existente `idx_cliente_usuario_ativo (usuario_id, ativo)` (migration `V2`) suporta diretamente o escopo principal da consulta.

---

## 2. Enum de Filtro (`PeriodoAniversariante`)

Pacote: `com.br.lfp.jujubas.cliente.dto`

| Valor | Janela de Datas | Total de Dias |
|---|---|---|
| `DIA` | `[hoje, hoje]` (padrão quando omitido) | `1` (`offset = 0`) |
| `SEMANA` | `[hoje, hoje.plusDays(6)]` | `7` (`offset = 0..6`) |

**Regra de parsing (`PeriodoAniversariante.fromParam(String raw)`)**:
- `raw == null` → retorna `DIA`.
- `raw.trim()` em maiúsculas (`Locale.ROOT`):
  - `"DIA"` → `DIA`
  - `"SEMANA"` → `SEMANA`
  - qualquer outro valor (incluindo string vazia `""` ou apenas espaços `"   "`) → lança `InvalidAniversariantePeriodoException("Parâmetro 'periodo' inválido. Valores permitidos: DIA, SEMANA.")` (HTTP `400 Bad Request`).

---

## 3. Projeção Interna de Repositório (`AniversarianteCandidato`)

Pacote: `com.br.lfp.jujubas.cliente.repository`  
Tipo: `record` Java imutável (nunca exposto no controller).

| Campo | Tipo Java | Origem |
|---|---|---|
| `id` | `Long` | `c.id` |
| `nome` | `String` | `c.nome` |
| `telefone` | `String` | `c.telefone` |
| `dataNascimento` | `LocalDate` | `c.dataNascimento` |

---

## 4. DTO Público de Saída (`AniversarianteResponse`)

Pacote: `com.br.lfp.jujubas.cliente.dto`  
Tipo: `record` Java imutável serializado em JSON camelCase.

| Campo JSON | Tipo Java | Tipo JSON | Nulável | Descrição / Regra |
|---|---|---|---|---|
| `id` | `Long` | `integer` (`int64`) | Não | Identificador único da cliente ativa |
| `nome` | `String` | `string` | Não | Nome cadastrado da cliente |
| `telefone` | `String` | `string` | Não | Telefone cadastrado íntegro (para montagem de `wa.me` no frontend) |
| `dataNascimento` | `LocalDate` | `string` (`YYYY-MM-DD`) | Não | Data de nascimento completa registrada na entidade `Cliente` |
| `diaAniversario` | `String` | `string` (`dd/MM`) | Não | Dia e mês formatados para exibição direta no Dashboard (ex.: `"24/12"`) |
| `aniversarioHoje` | `boolean` | `boolean` | Não | `true` quando dia e mês coincidem com `hoje` (`offset == 0`); `false` nos demais dias da janela |

Campos internos **nunca expostos**: `usuario`, `usuarioId`, `ativo`, `observacoesGerais`.

---

## 5. Query JPQL Consolidada (`ClienteRepository`)

Adicionada em `com.br.lfp.jujubas.cliente.repository.ClienteRepository`:

```jpql
SELECT new com.br.lfp.jujubas.cliente.repository.AniversarianteCandidato(
    c.id, c.nome, c.telefone, c.dataNascimento
)
FROM Cliente c
WHERE c.usuario.id = :usuarioId
  AND c.ativo = true
  AND c.dataNascimento IS NOT NULL
  AND (
      (EXTRACT(MONTH FROM c.dataNascimento) = :mesInicio
          AND EXTRACT(DAY FROM c.dataNascimento) BETWEEN :diaInicio AND :diaFimMesInicio)
      OR
      (:cruzaMes = true
          AND EXTRACT(MONTH FROM c.dataNascimento) = :mesFim
          AND EXTRACT(DAY FROM c.dataNascimento) BETWEEN 1 AND :diaFim)
  )
```

### Cálculo dos Parâmetros da Janela

Dado `hoje = LocalDate.now(clock)` e `fim = (periodo == DIA) ? hoje : hoje.plusDays(6)`:

| Parâmetro | Tipo | Cálculo |
|---|---|---|
| `usuarioId` | `Long` | `authenticatedUserProvider.getCurrentUserId()` |
| `mesInicio` | `int` | `hoje.getMonthValue()` |
| `diaInicio` | `int` | `hoje.getDayOfMonth()` |
| `cruzaMes` | `boolean` | `hoje.getMonthValue() != fim.getMonthValue()` |
| `diaFimMesInicio` | `int` | `cruzaMes ? hoje.lengthOfMonth() : fim.getDayOfMonth()` |
| `mesFim` | `int` | `fim.getMonthValue()` |
| `diaFim` | `int` | `fim.getDayOfMonth()` |

### Exemplos de Borda Verificados

| Cenário (`hoje`, `periodo`) | `fim` | `cruzaMes` | Ramificação 1 | Ramificação 2 |
|---|---|---|---|---|
| `2026-12-24`, `DIA` | `2026-12-24` | `false` | `mes=12, dia BETWEEN 24 AND 24` | desativada |
| `2026-12-29`, `SEMANA` (virada de ano) | `2027-01-04` | `true` | `mes=12, dia BETWEEN 29 AND 31` | `mes=1, dia BETWEEN 1 AND 4` |
| `2026-02-26`, `SEMANA` (não bissexto) | `2026-03-04` | `true` | `mes=2, dia BETWEEN 26 AND 28` | `mes=3, dia BETWEEN 1 AND 4` |
| `2028-02-26`, `SEMANA` (bissexto) | `2028-03-03` | `true` | `mes=2, dia BETWEEN 26 AND 29` | `mes=3, dia BETWEEN 1 AND 3` |
| `2026-04-28`, `SEMANA` (mês de 30 dias) | `2026-05-04` | `true` | `mes=4, dia BETWEEN 28 AND 30` | `mes=5, dia BETWEEN 1 AND 4` |

---

## 6. Algoritmo de Mapeamento, Segurança Defensiva e Ordenação (`AniversarianteService`)

1. Converter o parâmetro recebido: `PeriodoAniversariante periodo = PeriodoAniversariante.fromParam(periodoParam)` (falha cedo com `400` antes de consultar autenticação/banco).
2. Resolver `usuarioId = authenticatedUserProvider.getCurrentUserId()`.
3. Calcular `hoje = LocalDate.now(clock)` e `totalDias = (periodo == DIA) ? 1 : 7`, e `fim = hoje.plusDays(totalDias - 1)`.
4. Montar mapa cronológico da janela `Map<MonthDay, Integer> offsetsPorMesDia`:
   - Para `offset` de `0` até `totalDias - 1`: `offsetsPorMesDia.put(MonthDay.from(hoje.plusDays(offset)), offset)`.
   - `MonthDay` não carrega ano e aceita `29/02` normalmente quando `hoje.plusDays(offset)` cai em `29/02` de ano bissexto.
5. Consultar `clienteRepository.findCandidatosAniversariantes(usuarioId, mesInicio, diaInicio, diaFimMesInicio, cruzaMes, mesFim, diaFim)`.
6. Para cada candidato retornado:
   - Se `candidato.dataNascimento() == null`, ignorar silenciosamente.
   - Obter `Integer offset = offsetsPorMesDia.get(MonthDay.from(candidato.dataNascimento()))`.
   - Se `offset == null`, ignorar (garantia defensiva contra datas fora da janela, ex.: `29/02` em ano não bissexto).
   - Mapear para `AniversarianteResponse(id, nome, telefone, dataNascimento, FORMATADOR_DIA_MES.format(dataNascimento), offset == 0)`.
7. Ordenar pelo comparador determinístico:
   1. `offset` ASC (`0` = hoje primeiro, depois `1..6` — garante dezembro antes de janeiro na virada de ano)
   2. `nome` case-insensitive ASC (com desempate natural `String::compareTo`)
   3. `id` ASC
8. Retornar lista vazia (`[]`) se nenhuma cliente corresponder ao período.

---

## 7. Grafo de Dependências entre Módulos (DAG Acíclico)

```mermaid
flowchart LR
    cliente["cliente<br/>(AniversarianteController,<br/>AniversarianteService,<br/>ClienteRepository,<br/>AniversarianteResponse,<br/>PeriodoAniversariante,<br/>ClienteExceptionHandler)"]
    auth["auth<br/>(AuthenticatedUserProvider,<br/>JwtService, SecurityConfig,<br/>ApiErrorResponse)"]
    catalogo["catalogo"]
    agenda["agenda"]
    financeiro["financeiro"]

    cliente --> auth
    catalogo --> auth
    agenda --> auth
    agenda --> cliente
    agenda --> catalogo
    financeiro --> auth
```

Zero dependências circulares: `auth`, `catalogo`, `agenda` e `financeiro` não sofrem nenhuma alteração.
