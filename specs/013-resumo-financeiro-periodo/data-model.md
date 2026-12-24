# Data Model: Resumo Financeiro por Período (`[S4-04]`)

**Feature**: `013-resumo-financeiro-periodo` | **Date**: `2026-12-24` | **Plan**: [plan.md](./plan.md)

Este documento descreve as entidades existentes consultadas (inalteradas), a projeção agregada de leitura, o DTO de resposta, as fórmulas monetárias exatas em `BigDecimal`, as exceções, as consultas JPQL, a matriz de respostas HTTP e o grafo acíclico de dependências entre módulos.

---

## 1. Entidades Persistidas (Existentes — Inalteradas)

Nenhuma entidade JPA é alterada e **nenhuma migration Flyway** é criada (`V1`–`V3` inalteradas; `spring.jpa.hibernate.ddl-auto=validate` mantido).

| Entidade | Tabela | Campos Consultados | Índice Existente | Restrições Relevantes |
|---|---|---|---|---|
| `Atendimento` (`agenda.entity`) | `atendimento` | `usuario_id`, `status`, `data_hora`, `valor_total` (`NUMERIC(10, 2)`) | `idx_atendimento_usuario` | Apenas `status = CONCLUIDO` entra na agregação; `AGENDADO` e `CANCELADO` são excluídos. |
| `Despesa` (`financeiro.entity`) | `despesa` | `usuario_id`, `data` (`DATE`), `valor` (`NUMERIC(10, 2)`) | `idx_despesa_usuario` | Despesas excluídas fisicamente (`[S4-03]`) não existem mais na tabela e não afetam o total. |

---

## 2. Projeção Agregada de Leitura (`com.br.lfp.jujubas.agenda.repository`)

### `FaturamentoConcluidoResumo` (record)

| Campo | Tipo | Origem JPQL | Observações |
|---|---|---|---|
| `quantidadeAtendimentosConcluidos` | `Long` | `COUNT(a)` | `0L` quando não há atendimentos concluídos (normalizado defensivamente se `null`). |
| `faturamentoBruto` | `BigDecimal` | `SUM(a.valorTotal)` | Pode ser `null` no SQL quando não há registros correspondentes; convertido para `0.00` em `ResumoFinanceiroService`. |

---

## 3. DTO de Saída (`com.br.lfp.jujubas.financeiro.dto`)

### `ResumoFinanceiroResponse` (record de saída para `GET /financeiro/resumo`)

| Campo | Tipo | Escala / Formato | Origem / Fórmula |
|---|---|---|---|
| `dataInicio` | `LocalDate` | ISO-8601 (`yyyy-MM-dd`) | Parâmetro informado ou 1º dia do mês civil corrente (`Clock`). |
| `dataFim` | `LocalDate` | ISO-8601 (`yyyy-MM-dd`) | Parâmetro informado ou último dia do mês civil corrente (`Clock`). |
| `quantidadeAtendimentosConcluidos` | `long` | Inteiro `>= 0` | `resumo.quantidadeAtendimentosConcluidos()` (default `0L`). |
| `faturamentoBruto` | `BigDecimal` | Escala 2 (`HALF_UP`) | Soma de `Atendimento.valorTotal` onde `status = CONCLUIDO` (default `0.00`). |
| `valorSalao` | `BigDecimal` | Escala 2 (`HALF_UP`) | `faturamentoBruto * 0.60` (default `0.00`). |
| `valorProfissional` | `BigDecimal` | Escala 2 (`HALF_UP`) | `faturamentoBruto * 0.40` (default `0.00`). |
| `totalDespesas` | `BigDecimal` | Escala 2 (`HALF_UP`) | Soma de `Despesa.valor` no período (default `0.00`). |
| `saldoLiquido` | `BigDecimal` | Escala 2 (`HALF_UP`) | `valorSalao - totalDespesas` (pode ser negativo; default `0.00`). |

> Nota de contrato: a entidade `Usuario` e qualquer identificador interno de cabeleireira (`usuarioId`) jamais são expostos no JSON de resposta.

---

## 4. Regras de Cálculo Monetário (`BigDecimal` + `RoundingMode.HALF_UP`)

Constantes em `ResumoFinanceiroService`:
- `ZERO_MONETARIO = new BigDecimal("0.00")`
- `PERCENTUAL_SALAO = new BigDecimal("0.60")`
- `PERCENTUAL_PROFISSIONAL = new BigDecimal("0.40")`

### Exemplos Verificáveis

| Cenário | `qtd` | `faturamentoBruto` | `valorSalao` (60%) | `valorProfissional` (40%) | `totalDespesas` | `saldoLiquido` (`60% - despesas`) |
|---|---|---|---|---|---|---|
| Período normal | `4` | `1000.00` | `600.00` | `400.00` | `180.50` | `419.50` |
| Arredondamento `HALF_UP` (centavo ímpar) | `1` | `100.01` | `60.01` | `40.00` | `0.00` | `60.01` |
| Arredondamento `HALF_UP` (`0.01`) | `1` | `0.01` | `0.01` | `0.00` | `0.00` | `0.01` |
| Arredondamento `HALF_UP` (`33.35`) | `1` | `33.35` | `20.01` | `13.34` | `5.00` | `15.01` |
| Período vazio (sem movimentação) | `0` | `0.00` | `0.00` | `0.00` | `0.00` | `0.00` |
| Apenas despesas (saldo negativo) | `0` | `0.00` | `0.00` | `0.00` | `250.75` | `-250.75` |
| Despesas maiores que 60% do salão | `2` | `500.00` | `300.00` | `200.00` | `420.00` | `-120.00` |

> Invariante matemática: para qualquer valor `v` com 2 casas decimais (`k` centavos), `round_half_up(0.60 * v) + round_half_up(0.40 * v) == v` é sempre verdadeiro porque `0.5` nunca ocorre em `0.6k` ou `0.4k`.

---

## 5. Exceções e Tratamento (`com.br.lfp.jujubas.financeiro.exception`)

- **`InvalidResumoFinanceiroFilterException`**: estende `RuntimeException`, lançada por `ResumoFinanceiroService` quando:
  - Apenas uma das datas é informada: `"Informe ambos os parâmetros 'dataInicio' e 'dataFim' para filtrar por período."`
  - `dataInicio.isAfter(dataFim)`: `"Data inicial não pode ser posterior à data final."`
- **`ResumoFinanceiroExceptionHandler`**: `@RestControllerAdvice(assignableTypes = ResumoFinanceiroController.class)` + `@Order(Ordered.HIGHEST_PRECEDENCE)`:
  - `InvalidResumoFinanceiroFilterException` → `400 Bad Request` (`ApiErrorResponse`).
  - `MethodArgumentTypeMismatchException` → `400 Bad Request` (`ApiErrorResponse` com `"Parâmetro inválido: " + ex.getName() + "."`).

---

## 6. Consultas Agregadas Adicionadas nos Repositórios

### `AtendimentoRepository` (`agenda.repository`)

```java
@Query("""
        SELECT new com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo(
            COUNT(a), SUM(a.valorTotal)
        )
        FROM Atendimento a
        WHERE a.usuario.id = :usuarioId
          AND a.status = :statusConcluido
          AND a.dataHora >= :inicioInclusivo
          AND a.dataHora < :fimExclusivo
        """)
FaturamentoConcluidoResumo summarizeConcluidosByUsuarioIdAndPeriodo(
        @Param("usuarioId") Long usuarioId,
        @Param("statusConcluido") StatusAtendimento statusConcluido,
        @Param("inicioInclusivo") LocalDateTime inicioInclusivo,
        @Param("fimExclusivo") LocalDateTime fimExclusivo);
```

- Conversão da janela: `inicioInclusivo = dataInicio.atStartOfDay()`, `fimExclusivo = dataFim.plusDays(1).atStartOfDay()`.
- Filtro de status: sempre `StatusAtendimento.CONCLUIDO`.
- Todos os métodos existentes de `AtendimentoRepository` permanecem intactos.

### `DespesaRepository` (`financeiro.repository`)

```java
@Query("""
        SELECT SUM(d.valor)
        FROM Despesa d
        WHERE d.usuario.id = :usuarioId
          AND d.data >= :inicio
          AND d.data <= :fim
        """)
BigDecimal sumValorByUsuarioIdAndPeriodo(
        @Param("usuarioId") Long usuarioId,
        @Param("inicio") LocalDate inicio,
        @Param("fim") LocalDate fim);
```

- Limites inclusivos `d.data >= :inicio` e `d.data <= :fim`.
- Todos os 12 métodos existentes de `DespesaRepository` (4 legados + 8 de `[S4-03]`) permanecem intactos.

---

## 7. Matriz de Validação e Respostas HTTP

| Cenário | HTTP | Handler | Corpo |
|---|---|---|---|
| Período válido informado (`dataInicio` e `dataFim`) | `200 OK` | `ResumoFinanceiroController` | `ResumoFinanceiroResponse` |
| Ambas as datas omitidas (padrão mês civil corrente) | `200 OK` | `ResumoFinanceiroController` | `ResumoFinanceiroResponse` com 1º e último dia do mês atual |
| Período sem atendimentos concluídos e/ou despesas | `200 OK` | `ResumoFinanceiroController` | `ResumoFinanceiroResponse` com `0` e `0.00` (sem `null`) |
| `dataInicio` posterior a `dataFim` | `400 Bad Request` | `ResumoFinanceiroExceptionHandler` | `ApiErrorResponse` |
| Apenas `dataInicio` ou apenas `dataFim` informada | `400 Bad Request` | `ResumoFinanceiroExceptionHandler` | `ApiErrorResponse` |
| Data em formato inválido (`yyyy-MM-dd` esperado) | `400 Bad Request` | `ResumoFinanceiroExceptionHandler` | `ApiErrorResponse` |
| Token JWT ausente, malformado, assinatura inválida ou expirado | `401 Unauthorized` | `RestAuthenticationEntryPoint` | `ApiErrorResponse` |
| Acesso negado pelo filtro de segurança | `403 Forbidden` | `RestAccessDeniedHandler` | `ApiErrorResponse` |
| Método HTTP não suportado (ex.: `POST /financeiro/resumo`) | `405 Method Not Allowed` | `GlobalSecurityExceptionHandler` | `ApiErrorResponse` |

---

## 8. Grafo Acíclico de Dependências entre Módulos

```mermaid
flowchart LR
    C["ResumoFinanceiroController (financeiro.controller)"] --> S["ResumoFinanceiroService (financeiro.service)"]
    S --> DR["DespesaRepository (financeiro.repository)"]
    S --> AR["AtendimentoRepository (agenda.repository)"]
    S --> PROJ["FaturamentoConcluidoResumo (agenda.repository)"]
    S --> ST["StatusAtendimento (agenda.entity)"]
    S --> AUP["AuthenticatedUserProvider (auth.security)"]
    S --> DTO["ResumoFinanceiroResponse (financeiro.dto)"]
    S --> EX["InvalidResumoFinanceiroFilterException (financeiro.exception)"]
    H["ResumoFinanceiroExceptionHandler (financeiro.exception)"] --> C
    H --> ERR["ApiErrorResponse (auth.dto)"]
```

DAG estritamente acíclico (`financeiro -> auth` e `financeiro -> agenda -> {cliente, catalogo, auth}`); zero dependências circulares.
