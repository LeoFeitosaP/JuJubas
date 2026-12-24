# Implementation Plan: Resumo Financeiro por Período com Divisão 60/40 e Abatimento de Despesas

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/013-resumo-financeiro-periodo/spec.md`

## Summary

Implementar no backend do Software da Juju (card **[S4-04]**) o endpoint **`GET /financeiro/resumo`** no módulo **`financeiro`** para consolidar, no período informado (`dataInicio`/`dataFim` em `LocalDate`, ou automaticamente o mês civil corrente via `Clock` quando ambos omitidos), a quantidade de atendimentos `CONCLUIDO`, o **faturamento bruto**, a divisão **60% salão / 40% profissional**, o **total de despesas** e o **saldo líquido** (`valorSalao - totalDespesas`), 100% em `BigDecimal` com `RoundingMode.HALF_UP` e escala 2 (retornando `0.00` quando não houver movimentação e preservando valores negativos). Conforme consolidado em [research.md](./research.md), a arquitetura mantém o grafo acíclico (`financeiro -> {auth, agenda}`), reutiliza índices existentes sem migrations Flyway, usa 2 consultas agregadas JPQL tipadas seguras para PostgreSQL (uma em `AtendimentoRepository` retornando `FaturamentoConcluidoResumo` e uma em `DespesaRepository` retornando `BigDecimal`), isola erros em `ResumoFinanceiroExceptionHandler` (`400` para período inválido/incompleto/malformado), adiciona 3 suítes de testes espelhadas em `financeiro/{repository,service,controller}` e atualiza a collection Postman versionada com a pasta `11 - Resumo Financeiro (60/40)`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`–`V3` inalteradas; índices `idx_atendimento_usuario` e `idx_despesa_usuario` já existem), `spring.jpa.hibernate.ddl-auto=validate`  
**Testing**: JUnit 5 + Mockito + `Clock.fixed(...)` (unitário de serviço), inspeção estrutural via reflexão das `@Query` JPQL (repositório) e `@WebMvcTest` com `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider` e `ResumoFinanceiroExceptionHandler` reais (controlador); execução via `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Resumo financeiro consolidado em `< 1 s` para até `2.000` atendimentos e `2.000` despesas por profissional (`SC-005`), via 2 queries agregadas escalares (`COUNT`/`SUM`) no PostgreSQL  
**Constraints**: Artefatos novos de negócio/API/testes encapsulados em `com.br.lfp.jujubas.financeiro` (com apenas projeção de leitura e query agregada adicionadas em `agenda.repository`); DAG acíclico (`financeiro -> {auth, agenda}`); entidades `Atendimento`/`Despesa` e migrations inalteradas; `BigDecimal` exclusivo com `RoundingMode.HALF_UP` e escala 2; zero exposição de entidade JPA; HTTP semântico (`200`, `400`, `401`, `403`, `405`) com zero `500`; zero credenciais hardcoded no Postman  
**Scale/Scope**: 2 arquivos de produção atualizados (`AtendimentoRepository`, `DespesaRepository`) + 6 arquivos de produção novos (`FaturamentoConcluidoResumo`, `ResumoFinanceiroResponse`, `InvalidResumoFinanceiroFilterException`, `ResumoFinanceiroExceptionHandler`, `ResumoFinanceiroService`, `ResumoFinanceiroController`); 3 novas suítes de testes espelhadas em `financeiro/{repository,service,controller}`; 1 collection Postman atualizada (`software-da-juju.postman_collection.json`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Reutiliza infraestrutura existente, sem novas dependências Maven e sem migrations Flyway (R1, R4, R6). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL e Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Controller, Service, DTO e exceção encapsulados em `financeiro/`; leitura agregada de `agenda.repository` sem ciclos (`financeiro -> {auth, agenda}`); testes espelhados em `src/test/java/com/br/lfp/jujubas/financeiro/{repository,service,controller}` (R1, R6). |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | `V1`–`V3` inalteradas; `Atendimento.java` e `Despesa.java` preservadas; zero credenciais hardcoded no Postman (R4, R7). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` protege `anyRequest().authenticated()` e libera `GET` no CORS; `AuthenticatedUserProvider.getCurrentUserId()` filtra ambas as agregações por `usuario.id = :usuarioId` (R1, R5). |
| **5. Precisão Monetária & Temporal (`BigDecimal` / `LocalDate`)** | PASS | PASS | 100% em `BigDecimal` com `RoundingMode.HALF_UP` e escala 2; `dataInicio`/`dataFim` em `LocalDate` e janela semiaberta `LocalDateTime` para `Atendimento` (R2, R3, R4). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | `ResumoFinanceiroResponse` dedicado; zero exposição de `Atendimento`, `Despesa` ou `Usuario` (R2, [data-model.md](./data-model.md)). |
| **5. Ciclo de Vida (`CONCLUIDO`) e Regra 60/40** | PASS | PASS | Filtro estrito `a.status = :statusConcluido` (`CONCLUIDO`); `valorSalao` 60%, `valorProfissional` 40%, `saldoLiquido = valorSalao - totalDespesas` (R3, R4). |
| **7. Validação e HTTP Semântico sem `500`** | PASS | PASS | `200`, `400` (`dataInicio > dataFim`, período incompleto, data malformada), `401`/`403` e `405` padronizados com `ApiErrorResponse` (R2, R5). |

**Resultado**: todos os gates aprovados antes e depois da Fase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/013-resumo-financeiro-periodo/
├── spec.md                                # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                    # Checklist de qualidade da especificação (16/16)
├── plan.md                                # Este arquivo (/speckit.plan)
├── research.md                            # Phase 0: decisões técnicas R1–R7
├── data-model.md                          # Phase 1: projeção, DTO, fórmulas 60/40, JPQL, matriz HTTP e DAG
├── quickstart.md                          # Phase 1: guia executável de validação
├── contracts/
│   └── resumo-financeiro-api.yaml         # Contrato OpenAPI 3.1 (GET /financeiro/resumo)
└── tasks.md                               # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
├── docs/
│   └── postman/
│       └── software-da-juju.postman_collection.json                         # Atualizado: metadados (28 endpoints) + pasta 11 (Resumo Financeiro)
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                            # Inalterado
    │   ├── cliente/                                                         # Inalterado
    │   ├── catalogo/                                                        # Inalterado
    │   ├── agenda/
    │   │   └── repository/
    │   │       ├── FaturamentoConcluidoResumo.java                          # Novo: record de projeção (COUNT, SUM)
    │   │       └── AtendimentoRepository.java                               # Atualizado: + summarizeConcluidosByUsuarioIdAndPeriodo
    │   └── financeiro/
    │       ├── entity/
    │       │   └── Despesa.java                                             # Inalterado
    │       ├── dto/
    │       │   └── ResumoFinanceiroResponse.java                            # Novo: record de saída com todos os componentes monetários
    │       ├── exception/
    │       │   ├── InvalidResumoFinanceiroFilterException.java              # Novo: exceção 400 (intervalo invertido / incompleto)
    │       │   └── ResumoFinanceiroExceptionHandler.java                    # Novo: @RestControllerAdvice escopado a ResumoFinanceiroController
    │       ├── repository/
    │       │   └── DespesaRepository.java                                   # Atualizado: + sumValorByUsuarioIdAndPeriodo
    │       ├── service/
    │       │   └── ResumoFinanceiroService.java                             # Novo: Clock, período padrão, cálculo 60/40 BigDecimal e isolamento
    │       └── controller/
    │           └── ResumoFinanceiroController.java                          # Novo: GET /financeiro/resumo com OpenAPI
    └── test/java/com/br/lfp/jujubas/
        └── financeiro/
            ├── repository/
            │   └── ResumoFinanceiroQueryContractTest.java                   # Novo: validação estrutural das 2 @Query JPQL e projeção
            ├── service/
            │   └── ResumoFinanceiroServiceTest.java                         # Novo: unitários BigDecimal, HALF_UP, Clock, vazio 0.00 e negativo
            └── controller/
                └── ResumoFinanceiroControllerSecurityAndIsolationTest.java  # Novo: @WebMvcTest (200/400/401, isolamento A vs B, usuarioId ignorado)
```

**Structure Decision**: Preserva integralmente o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todos os componentes de exposição, negócio, DTO, exceção e testes ficam encapsulados em `com.br.lfp.jujubas.financeiro`, com apenas a projeção de leitura `FaturamentoConcluidoResumo` e a query agregada adicionadas em `agenda.repository` para evitar acoplamento cruzado de entidades e manter DAG acíclico.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência, migration ou abstração extra foi adicionada.
