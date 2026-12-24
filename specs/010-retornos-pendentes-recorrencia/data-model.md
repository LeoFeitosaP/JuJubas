# Data Model & Query Design: Consulta de Retornos Pendentes (Alertas de Recorrência)

**Feature**: `010-retornos-pendentes-recorrencia` | **Card**: `[S4-01]` | **Data**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

Nenhuma tabela ou coluna nova é adicionada ao banco PostgreSQL. As migrations existentes (`V1`..`V3`) permanecem inalteradas com `spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`.

---

## 1. Entidades Existentes Consultadas (Somente Leitura)

| Entidade | Módulo | Tabela | Campos Utilizados na Regra |
|---|---|---|---|
| `Atendimento` | `agenda` | `atendimento` | `id`, `usuario_id`, `cliente_id`, `data_hora`, `status` (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) |
| `ItemAtendimento` | `agenda` | `item_atendimento` | `atendimento_id`, `servico_id` |
| `Servico` | `catalogo` | `servico` | `id`, `usuario_id`, `categoria`, `nome_variacao`, `dias_recorrencia` (`INTEGER`, nullable) |
| `Cliente` | `cliente` | `cliente` | `id`, `usuario_id`, `nome`, `telefone`, `ativo` (`BOOLEAN`) |
| `Usuario` | `auth` | `usuario` | `id` (obtido exclusivamente via `AuthenticatedUserProvider.getCurrentUserId()`) |

**Observações de domínio**:
- `cliente.ativo = true` é exigido: clientes inativadas logicamente não geram alertas proativos de retorno.
- `servico.ativo` **não** é filtrado: se uma cliente ativa concluiu um serviço recorrente posteriormente inativado no catálogo, ela continua sendo monitorada para retorno.
- `atendimento.anotacoes_tecnicas` e `item_atendimento.preco_praticado` não são carregados na projeção para manter a consulta leve.

---

## 2. Projeção Interna de Repositório (`RetornoPendenteCandidato`)

Pacote: `com.br.lfp.jujubas.agenda.repository`  
Tipo: `record` Java imutável (nunca exposto no controller).

| Campo | Tipo Java | Origem |
|---|---|---|
| `clienteId` | `Long` | `c.id` |
| `nome` | `String` | `c.nome` |
| `telefone` | `String` | `c.telefone` |
| `servicoId` | `Long` | `s.id` |
| `categoria` | `String` | `s.categoria` |
| `nomeVariacao` | `String` | `s.nomeVariacao` |
| `diasRecorrencia` | `Integer` | `s.diasRecorrencia` |
| `atendimentoId` | `Long` | `a.id` |
| `dataHora` | `LocalDateTime` | `a.dataHora` |

---

## 3. DTO Público de Saída (`RetornoPendenteResponse`)

Pacote: `com.br.lfp.jujubas.agenda.dto`  
Tipo: `record` Java imutável serializado em JSON camelCase.

| Campo JSON | Tipo Java | Tipo JSON | Nulável | Descrição / Regra |
|---|---|---|---|---|
| `clienteId` | `Long` | `integer` (`int64`) | Não | Identificador da cliente ativa proprietária do alerta |
| `nome` | `String` | `string` | Não | Nome cadastrado da cliente |
| `telefone` | `String` | `string` | Não | Telefone cadastrado íntegro (para montagem de `wa.me` no frontend) |
| `servicoId` | `Long` | `integer` (`int64`) | Não | Identificador do serviço de referência mais urgente |
| `categoria` | `String` | `string` | Não | Categoria do serviço de referência |
| `nomeVariacao` | `String` | `string` | Não | Nome/variação do serviço de referência |
| `diasRecorrencia` | `Integer` | `integer` (`int32`) | Não | Prazo de recorrência do serviço (`> 0`) |
| `dataUltimoAtendimento` | `LocalDate` | `string` (`YYYY-MM-DD`) | Não | Data calendário do último atendimento `CONCLUIDO` do serviço de referência |
| `dataPrevistaRetorno` | `LocalDate` | `string` (`YYYY-MM-DD`) | Não | `dataUltimoAtendimento.plusDays(diasRecorrencia)` (`<= hoje`) |
| `diasEmAtraso` | `Long` | `integer` (`int64`) | Não | `ChronoUnit.DAYS.between(dataPrevistaRetorno, hoje)` (`>= 0`; `0` quando vence hoje) |

---

## 4. Query JPQL Consolidada (Anti-`N+1`)

Adicionada em `com.br.lfp.jujubas.agenda.repository.AtendimentoRepository`:

```jpql
SELECT new com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato(
    c.id, c.nome, c.telefone,
    s.id, s.categoria, s.nomeVariacao, s.diasRecorrencia,
    a.id, a.dataHora
)
FROM Atendimento a
JOIN a.cliente c
JOIN a.itens i
JOIN i.servico s
WHERE a.usuario.id = :usuarioId
  AND c.usuario.id = :usuarioId
  AND c.ativo = true
  AND s.usuario.id = :usuarioId
  AND a.status = :statusConcluido
  AND s.diasRecorrencia IS NOT NULL
  AND s.diasRecorrencia > 0
  AND NOT EXISTS (
      SELECT 1 FROM Atendimento futuro
      WHERE futuro.usuario.id = :usuarioId
        AND futuro.cliente.id = c.id
        AND futuro.status = :statusAgendado
        AND futuro.dataHora >= :inicioDeHoje
  )
ORDER BY a.dataHora DESC, a.id DESC
```

**Parâmetros**:
- `usuarioId`: `Long` (extraído do JWT via `AuthenticatedUserProvider.getCurrentUserId()`)
- `statusConcluido`: `StatusAtendimento.CONCLUIDO`
- `statusAgendado`: `StatusAtendimento.AGENDADO`
- `inicioDeHoje`: `LocalDate.now(clock).atStartOfDay()` (`LocalDateTime`)

**Invariantes garantidas na query**:
- Defesa em profundidade: `usuario.id = :usuarioId` aplicado explicitamente em `a`, `c`, `s` e `futuro`.
- Agendamentos futuros (`dataHora >= inicioDeHoje`) da mesma cliente e profissional suprimem o alerta; agendamentos antigos abandonados (`dataHora < inicioDeHoje`) não mascaram retornos reais em atraso.
- Uma única consulta SQL sem `N+1` e sem carregamento de colunas desnecessárias (`TEXT`).

---

## 5. Algoritmo de Elegibilidade, Consolidação e Ordenação (`RetornoPendenteService`)

1. Resolver `usuarioId = authenticatedUserProvider.getCurrentUserId()`.
2. Calcular `hoje = LocalDate.now(clock)` e `inicioDeHoje = hoje.atStartOfDay()`.
3. Executar `atendimentoRepository.findCandidatosRetornoPendente(usuarioId, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje)`.
4. **Última conclusão por `(clienteId, servicoId)`**: como a query já retorna ordenado `a.dataHora DESC, a.id DESC`, percorrer mantendo apenas a primeira (mais recente) ocorrência para cada par `(clienteId, servicoId)`. Isso assegura que uma repetição recente do mesmo serviço substitua conclusões antigas já vencidas.
5. **Cálculo de prazo e filtro de vencimento**: para cada último registro de `(clienteId, servicoId)`:
   - `dataUltimoAtendimento = candidato.dataHora().toLocalDate()`
   - `dataPrevistaRetorno = dataUltimoAtendimento.plusDays(candidato.diasRecorrencia())`
   - Manter apenas se `!dataPrevistaRetorno.isAfter(hoje)` (`dataPrevistaRetorno <= hoje`).
   - `diasEmAtraso = ChronoUnit.DAYS.between(dataPrevistaRetorno, hoje)` (`>= 0`).
6. **Consolidação por cliente (no máximo 1 alerta por `clienteId`)**: se a mesma cliente tiver múltiplos serviços recorrentes elegíveis, escolher o mais urgente pelo comparador determinístico:
   1. `dataPrevistaRetorno` ASC (maior `diasEmAtraso` primeiro)
   2. `dataUltimoAtendimento` DESC
   3. `servicoId` ASC
7. **Ordenação final para o Dashboard**: ordenar `List<RetornoPendenteResponse>` por:
   1. `diasEmAtraso` DESC (`dataPrevistaRetorno` ASC)
   2. `nome` case-insensitive ASC (com desempate natural `String::compareTo`)
   3. `clienteId` ASC
8. Retornar lista vazia (`[]`) se nenhum candidato permanecer elegível.

---

## 6. Grafo de Dependências entre Módulos (DAG Acíclico)

```mermaid
flowchart LR
    agenda["agenda<br/>(RetornoPendenteController,<br/>RetornoPendenteService,<br/>AtendimentoRepository,<br/>RetornoPendenteResponse)"]
    auth["auth<br/>(AuthenticatedUserProvider,<br/>JwtService, SecurityConfig,<br/>ApiErrorResponse)"]
    cliente["cliente<br/>(Cliente)"]
    catalogo["catalogo<br/>(Servico)"]
    financeiro["financeiro"]

    agenda --> auth
    agenda --> cliente
    agenda --> catalogo
    cliente --> auth
    catalogo --> auth
    financeiro --> auth
```

Zero dependências circulares: `cliente`, `catalogo`, `auth` e `financeiro` não conhecem `agenda`.
