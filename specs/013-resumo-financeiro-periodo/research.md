# Research: Resumo Financeiro por Período (`[S4-04]`)

**Feature**: `013-resumo-financeiro-periodo` | **Date**: `2026-12-24` | **Plan**: [plan.md](./plan.md)

Este documento consolida as decisões técnicas da Fase 0 para implementar o endpoint de resumo financeiro por período (divisão 60% salão / 40% profissional e abatimento de despesas) no módulo `financeiro` com isolamento estrito por cabeleireira autenticada. A dúvida de negócio em `FR-007` (base de abatimento do saldo líquido) foi resolvida com a **Opção A** (`valorSalao - totalDespesas`), fundamentada na Constituição do projeto e no modelo de despesas operacionais de `[S4-03]`. Não há esclarecimentos pendentes.

---

### R1 — Isolamento Modular Acíclico (`financeiro -> {auth, agenda}`)

- **Decision**: Concentrar os novos componentes de exposição, negócio, DTO e exceção exclusivamente em `backend/src/main/java/com/br/lfp/jujubas/financeiro/`:
  - `dto/ResumoFinanceiroResponse.java`
  - `exception/InvalidResumoFinanceiroFilterException.java`
  - `exception/ResumoFinanceiroExceptionHandler.java`
  - `service/ResumoFinanceiroService.java`
  - `controller/ResumoFinanceiroController.java`
  Para a leitura agregada de atendimentos concluídos sem violar fronteiras de repositório entre domínios, adicionar em `agenda/repository/` apenas o record de projeção `FaturamentoConcluidoResumo.java` e 1 método `@Query` de agregação em `AtendimentoRepository.java`. Em `financeiro/repository/DespesaRepository.java`, adicionar 1 método `@Query` de soma. Os testes ficam espelhados em `backend/src/test/java/com/br/lfp/jujubas/financeiro/{repository,service,controller}`.
  O grafo de dependências permanece estritamente acíclico: `financeiro -> auth` e `financeiro -> agenda -> {cliente, catalogo, auth}`. Nenhuma alteração é realizada em `auth`, `cliente`, `catalogo`, `Atendimento.java`, `Despesa.java`, `DespesaService.java`, `DespesaController.java`, `DespesaExceptionHandler.java`, `SecurityConfig.java` ou `backend/pom.xml`.
- **Rationale**: Respeita integralmente o Monólito Modular da Constituição e a restrição explícita do card `[S4-04]` de manter Controller, Service e DTOs do resumo em `financeiro`, consultando os atendimentos concluídos de `agenda` sem criar dependências circulares nem refatorar componentes estáveis de `[S4-03]`.
- **Alternatives considered**:
  - *Reaproveitar `DespesaController` / `DespesaExceptionHandler`*: descartado porque o resumo consolida receitas e despesas sob a rota dedicada `/financeiro/resumo` (distinta de `/despesas`); separar controller, serviço e handler mantém alta coesão e evita risco de regressão no CRUD de despesas já entregue.
  - *Criar uma query de `Atendimento` dentro de `DespesaRepository`*: descartado para não acoplar o repositório de despesas à entidade JPA de outro domínio (`agenda`).
  - *Criar um módulo `relatorio` ou `common`*: descartado por alterar a estrutura obrigatória dos cinco domínios do projeto.

---

### R2 — Contrato REST e Resolução de Período (`GET /financeiro/resumo`)

- **Decision**: Expor `GET /financeiro/resumo` em `ResumoFinanceiroController` aceitando dois parâmetros de consulta opcionais em `LocalDate` com `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`:
  - `dataInicio`
  - `dataFim`
  Regras de resolução em `ResumoFinanceiroService`:
  - **Ambos omitidos (`dataInicio == null && dataFim == null`)**: assume o mês civil corrente usando `java.time.Clock` injetado (`YearMonth.from(LocalDate.now(clock))` → `atDay(1)` até `atEndOfMonth()`, inclusive), seguindo exatamente o padrão de construtor com `Clock` já consolidado em `AniversarianteService` e `RetornoPendenteService`.
  - **Apenas um informado (`(dataInicio != null) != (dataFim != null)`)**: lança `InvalidResumoFinanceiroFilterException` (`400 Bad Request`).
  - **Intervalo invertido (`dataInicio.isAfter(dataFim)`)**: lança `InvalidResumoFinanceiroFilterException` (`400 Bad Request`).
  - **Formato inválido**: Spring lança `MethodArgumentTypeMismatchException`, capturada por `ResumoFinanceiroExceptionHandler` (`400 Bad Request`).
  - As datas efetivas (`dataInicio` e `dataFim`) são sempre devolvidas em `ResumoFinanceiroResponse`.
- **Rationale**: Atende diretamente ao contrato descrito no card (`GET /financeiro/resumo` com `dataInicio` e `dataFim` e padrão do mês corrente), mantém testabilidade determinística (incluindo meses de 28, 29, 30 e 31 dias e anos bissextos) via `Clock` e evita janelas abertas ambíguas em relatórios de fechamento financeiro.
- **Alternatives considered**:
  - *Aceitar apenas `dataInicio` ou apenas `dataFim` com limite aberto*: descartado porque o resumo financeiro precisa sempre retornar um período delimitado (`dataInicio` e `dataFim`) consistente entre receitas e despesas.
  - *Chamar `LocalDate.now()` diretamente*: descartado por dificultar testes determinísticos de virada de mês e ano bissexto.

---

### R3 — Regras de Cálculo 100% em `BigDecimal` (`RoundingMode.HALF_UP`, Escala 2) e Base do `saldoLiquido`

- **Decision**: Executar todos os cálculos exclusivamente em `BigDecimal` com escala fixa de 2 casas decimais e `RoundingMode.HALF_UP`, usando constantes imutáveis (`PERCENTUAL_SALAO = new BigDecimal("0.60")`, `PERCENTUAL_PROFISSIONAL = new BigDecimal("0.40")`, `ZERO_MONETARIO = new BigDecimal("0.00")`):
  1. `faturamentoBruto` = soma de `valorTotal` de `Atendimento` com `status = CONCLUIDO` no período (se `null`, `0.00`), normalizada com `setScale(2, RoundingMode.HALF_UP)`.
  2. `valorSalao` (60%) = `faturamentoBruto.multiply(PERCENTUAL_SALAO).setScale(2, RoundingMode.HALF_UP)`.
  3. `valorProfissional` (40%) = `faturamentoBruto.multiply(PERCENTUAL_PROFISSIONAL).setScale(2, RoundingMode.HALF_UP)`.
  4. `totalDespesas` = soma de `valor` de `Despesa` no período (se `null`, `0.00`), normalizada com `setScale(2, RoundingMode.HALF_UP)`.
  5. `saldoLiquido` = `valorSalao.subtract(totalDespesas).setScale(2, RoundingMode.HALF_UP)` (**Opção A** resolvida em `FR-007`: despesas operacionais do salão abatidas da parcela de 60% do salão; valores negativos são preservados integralmente quando `totalDespesas > valorSalao`).
- **Rationale**:
  - Cumpre integralmente a Constituição (Seção 5: precisão monetária com `BigDecimal` e divisão 60/40) e o modelo de despesas operacionais do salão consolidado em `[S4-03]`, expondo todos os componentes (`faturamentoBruto`, `valorSalao`, `valorProfissional`, `totalDespesas`, `saldoLiquido`) de forma explícita no DTO de saída.
  - **Propriedade matemática exata**: para qualquer valor em centavos `v = k / 100` (`k ∈ ℤ`), `0.60 × v` e `0.40 × v` possuem apenas décimos de centavo pares (`{0, 2, 4, 6, 8}`), nunca `0.5`. Quando `k` não é múltiplo de `5`, `(6k mod 10) + (4k mod 10) = 10`, garantindo identicamente que `round_half_up(0.60 × v) + round_half_up(0.40 × v) == v` para todo montante válido (ex.: `0.01 → 0.01 + 0.00 = 0.01`, `100.01 → 60.01 + 40.00 = 100.01`, `100.02 → 60.01 + 40.01 = 100.02`, `33.35 → 20.01 + 13.34 = 33.35`).
- **Alternatives considered**:
  - *`saldoLiquido = faturamentoBruto - totalDespesas` (Opção B)*: descartado por não refletir o abatimento das despesas operacionais sobre a fatia líquida destinada ao salão após o repasse de 40% à profissional.
  - *`saldoLiquido = valorProfissional - totalDespesas` (Opção C)*: descartado porque as despesas cadastradas em `[S4-03]` representam despesas operacionais do salão (aluguel, energia, produtos), não gastos pessoais da profissional.
  - *Calcular `valorProfissional = faturamentoBruto - valorSalao`*: gera o mesmo resultado matemático para todo valor em centavos, mas multiplicar explicitamente por `0.40` com `HALF_UP` deixa a regra de negócio ainda mais legível e fiel ao enunciado.

---

### R4 — Consultas Agregadas JPQL Tipadas Seguras para PostgreSQL e Zero Migrations

- **Decision**: Adicionar exatamente **2 consultas agregadas JPQL tipadas** e **nenhuma migration Flyway** (`V1`–`V3` inalteradas; `idx_atendimento_usuario` e `idx_despesa_usuario` já existem; `spring.jpa.hibernate.ddl-auto=validate` mantido):
  1. Em `agenda/repository/AtendimentoRepository.java`:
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
     Janela semiaberta `[dataInicio.atStartOfDay(), dataFim.plusDays(1).atStartOfDay())`, espelhando `AtendimentoService.listar`.
  2. Em `financeiro/repository/DespesaRepository.java`:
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
  Em `ResumoFinanceiroService`, `null` retornado por `SUM(...)` (ou projeção nula em mocks/borda) é convertido defensivamente para `new BigDecimal("0.00")`, e `quantidadeAtendimentosConcluidos` nula para `0L`.
- **Rationale**:
  - Transfere apenas 2 agregados escalares do PostgreSQL em vez de carregar milhares de entidades `Atendimento`/`Despesa` em memória, garantindo resposta bem abaixo de 1 segundo (`SC-005`).
  - Evita deliberadamente `COALESCE(SUM(a.valorTotal), 0)` dentro de expressão `SELECT new ...`, prevenindo incompatibilidades de inferência de tipo de construtor no Hibernate/PostgreSQL (`0` como `Integer` vs `BigDecimal`).
  - A janela semiaberta `[inicioInclusivo, fimExclusivo)` garante que atendimentos às `00:00:00`, `23:59:59.999999` do último dia sejam incluídos sem depender de precisão de microssegundos.
  - Preserva o padrão `SUM` e `COUNT` padrão JPQL/ANSI SQL, mantendo compatibilidade total com `ddl-auto=validate`.
- **Alternatives considered**:
  - *`COALESCE(SUM(...), 0)` na JPQL*: descartado por risco de erro de resolução de construtor no Hibernate 6/7 com PostgreSQL quando `0` é inferido como `Integer`.
  - *Native SQL com `::numeric`*: descartado porque JPQL tipado mantém portabilidade e segue o padrão adotado em todo o repositório (`ClienteRepository`, `ServicoRepository`, `AtendimentoRepository`, `DespesaRepository`).
  - *Carregar `List<Atendimento>` e `List<Despesa>` e somar em Java*: descartado por tráfego desnecessário de dados à medida que o histórico do salão cresce.

---

### R5 — Segurança JWT, Isolamento de Domínio e Tratamento Global de Erros (Zero `500`)

- **Decision**:
  - `SecurityConfig` já exige JWT válido em `anyRequest().authenticated()` e permite `GET` no CORS — nenhuma alteração em `auth`.
  - `ResumoFinanceiroService` resolve `usuarioId` exclusivamente via `AuthenticatedUserProvider.getCurrentUserId()`, aplicando o filtro `usuario.id = :usuarioId` nas duas consultas agregadas e ignorando qualquer parâmetro externo como `usuarioId`.
  - `ResumoFinanceiroExceptionHandler` anotado com `@RestControllerAdvice(assignableTypes = ResumoFinanceiroController.class)` e `@Order(Ordered.HIGHEST_PRECEDENCE)` trata:
    - `InvalidResumoFinanceiroFilterException` → `400 Bad Request` (`ApiErrorResponse`)
    - `MethodArgumentTypeMismatchException` → `400 Bad Request` (`ApiErrorResponse` com `"Parâmetro inválido: " + ex.getName() + "."`)
  - Demais erros (`401`, `403`, `405`) permanecem sob responsabilidade de `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler` e `GlobalSecurityExceptionHandler`.
- **Rationale**: Replica exatamente o padrão consolidado em `DespesaExceptionHandler`, `ClienteExceptionHandler`, `ServicoExceptionHandler` e `AtendimentoExceptionHandler`, garantindo respostas JSON uniformes (`ApiErrorResponse`) sem vazamento de stack trace e zero `500`.
- **Alternatives considered**:
  - *Ampliar `DespesaExceptionHandler` para listar `ResumoFinanceiroController.class`*: descartado para não editar arquivo existente de `[S4-03]` e manter cada controller acoplado apenas ao seu próprio handler escopado.

---

### R6 — Estratégia de Testes Espelhados em `financeiro/`

- **Decision**: Criar 3 novas suítes em `backend/src/test/java/com/br/lfp/jujubas/financeiro/` espelhando os pacotes do módulo:
  1. `repository/ResumoFinanceiroQueryContractTest.java`: validação estrutural via reflexão das 2 novas `@Query` JPQL (filtros `usuario.id = :usuarioId`, `a.status = :statusConcluido`, janela semiaberta `[inicioInclusivo, fimExclusivo)` em `AtendimentoRepository`, limites inclusivos `d.data >= :inicio` e `d.data <= :fim` em `DespesaRepository`, ausência de `COALESCE(..., 0)` problemático, assinatura e construtor de `FaturamentoConcluidoResumo`, preservação integral dos métodos legados).
  2. `service/ResumoFinanceiroServiceTest.java`: testes unitários JUnit 5 + Mockito + `Clock.fixed(...)` validando cálculos exatos com `BigDecimal` (faturamento, 60%, 40%, despesas, saldo líquido), invariante de arredondamento `HALF_UP` (`0.01`, `100.01`, `100.02`, `33.35`), período padrão do mês corrente (incluindo mês de 30 dias e fevereiro em ano bissexto), período de um único dia, período vazio retornando `0.00` (inclusive quando `SUM` retorna `null` e `COUNT` retorna `0` ou `null`), saldo líquido negativo quando `totalDespesas > valorSalao`, parâmetro estrito `StatusAtendimento.CONCLUIDO` e `usuarioId` do provedor autenticado, e rejeição de `dataInicio > dataFim` e período incompleto (`apenas dataInicio` ou `apenas dataFim`).
  3. `controller/ResumoFinanceiroControllerSecurityAndIsolationTest.java`: `@WebMvcTest` com `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `ResumoFinanceiroService` e `ResumoFinanceiroExceptionHandler` reais, validando `GET /financeiro/resumo` (`200` período válido, padrão mês corrente, vazio `0.00`, saldo negativo), `400` (intervalo invertido, apenas `dataInicio`, apenas `dataFim`, data malformada), `401` (sem token, malformado, assinatura inválida, expirado), isolamento A vs B e parâmetro `usuarioId` forjado ignorado.
- **Rationale**: `backend/pom.xml` não inclui H2 nem Testcontainers; essa estratégia segue exatamente a convenção consolidada em `Despesa*Test` (`[S4-03]`) e executa rapidamente via `.\mvnw.cmd test`.
- **Alternatives considered**:
  - *Adicionar H2 ou Testcontainers*: descartado por exigir alterações fora do escopo em `backend/pom.xml` e/ou Docker obrigatório no ambiente de testes.

---

### R7 — Atualização da Collection Postman Versionada

- **Decision**: Atualizar `backend/docs/postman/software-da-juju.postman_collection.json`:
  - Atualizar metadados de descrição para refletir **28 endpoints**.
  - Adicionar a pasta **`11 - Resumo Financeiro (60/40)`** com 8 requests e scripts de teste reutilizando exclusivamente variáveis existentes (`{{baseUrl}}`, `{{token}}`, `{{tokenB}}`) sem credenciais hardcoded:
    1. Consultar resumo com período válido (`GET /financeiro/resumo?dataInicio=...&dataFim=...` → `200`, valida campos e precisão 60/40 e `saldoLiquido = valorSalao - totalDespesas`)
    2. Consultar resumo sem parâmetros — padrão mês corrente (`GET /financeiro/resumo` → `200`)
    3. Consultar resumo em período sem movimentação (`GET /financeiro/resumo?dataInicio=2020-01-01&dataFim=2020-01-31` → `200`, valida `0.00` e `quantidadeAtendimentosConcluidos == 0`)
    4. Consultar resumo da Cabeleireira B — isolamento (`GET /financeiro/resumo?dataInicio=...&dataFim=...` com `{{tokenB}}` → `200`)
    5. Intervalo inválido — data inicial posterior à final (`GET /financeiro/resumo?dataInicio=2026-12-31&dataFim=2026-12-01` → `400`)
    6. Intervalo incompleto — apenas `dataInicio` (`GET /financeiro/resumo?dataInicio=2026-12-01` → `400`)
    7. Data malformada (`GET /financeiro/resumo?dataInicio=data-invalida&dataFim=2026-12-31` → `400`)
    8. Acesso sem token JWT (`GET /financeiro/resumo` sem `Authorization` → `401`)
  - `backend/docs/postman/software-da-juju-local.postman_environment.json` **não precisa de alteração**, pois já declara `baseUrl`, `token` e `tokenB`.
- **Rationale**: Atende integralmente ao critério de aceitação do card e mantém o padrão executável das pastas `01`–`10` sem credenciais fixas.
- **Alternatives considered**:
  - *Criar uma collection Postman separada*: descartado porque o projeto mantém uma única collection unificada em `backend/docs/postman/`.
