# Implementation Plan: Vinculação de Múltiplos Itens de Atendimento com Preservação de Preço Praticado e Cálculo Automático do Valor Total

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-23 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/007-itens-atendimento-preco-praticado/spec.md`

## Summary

Consolidar no módulo `agenda` (card **[S3-02]**) a regra financeira dos itens de atendimento sobre a base entregue em `[S3-01]`: gravar atomicamente múltiplos `ItemAtendimento` por atendimento, copiar o `Servico.precoPadrao` vigente para `ItemAtendimento.precoPraticado` (ou aceitar um `precoPraticado` específico opcional, `≥ 0` e `@Digits(8,2)`), e calcular `Atendimento.valorTotal` exclusivamente no servidor como soma exata em `BigDecimal`. A abordagem (ver [research.md](./research.md)) move as regras de fotografia de preço e de soma para o domínio — `ItemAtendimento.registrar(servico, precoInformado)` e `Atendimento.recalcularValorTotal()` —, deixa `AtendimentoService.criar` como orquestrador fail-fast dentro de `@Transactional` (único `save` em cascata após todas as validações de posse), estende `ItemAtendimentoRequest` com `precoPraticado` opcional mantendo um construtor de conveniência para compatibilidade, atualiza a documentação OpenAPI do controller e entrega três novas suítes de testes em subpacotes espelhados (`agenda/entity`, `agenda/service`, `agenda/controller`), incluindo a prova de que reajustes no catálogo não alteram atendimentos já gravados. Escopo limitado à criação (FR-015); sem nova migration, sem nova dependência e sem tocar `auth`, `cliente`, `catalogo` ou `financeiro`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`..`V3` inalteradas; colunas `atendimento.valor_total` e `item_atendimento.preco_praticado` já `NUMERIC(10,2) NOT NULL`), `ddl-auto=validate`, `open-in-view=false`  
**Testing**: JUnit 5 + Mockito (testes de domínio e de serviço) + `@WebMvcTest` com JWT real (`TestJwtSupport`) para contratos/erros; `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Registro de atendimento com até 10 serviços concluído em < 1 s (SC-007); consultas por serviço com cache por `servicoId` na requisição, uma única gravação em cascata  
**Constraints**: Alterações de produção e de testes restritas a `com.br.lfp.jujubas.agenda`; `BigDecimal` escala 2 sem arredondamento silencioso (`RoundingMode.UNNECESSARY`) e nunca `float`/`double`; `valorTotal`, `status` e `usuarioId` do corpo ignorados; 400 para validação/carga malformada, 401 sem JWT, 404 anti-enumeração para serviços inexistentes/inativos/alheios; zero 500; DTOs dedicados (sem expor entidades)  
**Scale/Scope**: 4 arquivos de produção alterados (`ItemAtendimentoRequest`, `ItemAtendimento`, `Atendimento`, `AtendimentoService`) + ajuste de documentação em `AtendimentoController`; 3 novas classes de teste em subpacotes espelhados; suítes `[S3-01]` existentes mantidas verdes

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Sem dependências novas (Testcontainers/H2 rejeitados — R5), sem migration, sem consulta em lote no `catalogo` (R7). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL, Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todas as alterações em `agenda/` (`dto`, `entity`, `service`, `controller`) e testes em `src/test/java/com/br/lfp/jujubas/agenda/{entity,service,controller}`; `catalogo` apenas consultado via `ServicoRepository` existente. |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | Schema `V1` já suporta os campos; nenhuma alteração de mapeamento de colunas. |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `usuarioId` exclusivamente via `AuthenticatedUserProvider`; cada `servicoId` validado por `findByIdAndUsuarioIdAndAtivoTrue` + `DomainOwnershipGuard` (404 uniforme), antes de qualquer gravação. |
| **5. Precisão Monetária (`BigDecimal`/`NUMERIC(10,2)`)** | PASS | PASS | `precoPraticado` de entrada com `@PositiveOrZero @Digits(8,2)`; fábrica e soma com escala 2 e `UNNECESSARY` (R1, R3). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | `ItemAtendimentoRequest` (record) estendido; respostas `AtendimentoResponse`/`ItemAtendimentoResponse` inalteradas. |
| **5. Preservação de Histórico (`ItemAtendimento`)** | PASS | PASS | Fotografia por cópia de valor em `ItemAtendimento.registrar`; `valorTotal` = Σ `precoPraticado` via `recalcularValorTotal`; teste de reajuste no catálogo (R6). |
| **5. Ciclo de Vida do Atendimento** | PASS | PASS | Criação continua forçando `AGENDADO`; nenhuma transição nova (fora do escopo, `[S3-03]`). |
| **7. Validação e HTTP Semântico sem 500** | PASS | PASS | Bean Validation em elementos de lista ⇒ 400 via `GlobalSecurityExceptionHandler`; `DomainResourceNotFoundException` ⇒ 404; restrições de entrada espelham as da entidade/coluna, evitando falha na persistência. |

**Resultado**: todos os gates aprovados antes e depois do design; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/007-itens-atendimento-preco-praticado/
├── spec.md                          # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md              # Checklist de qualidade da especificação
├── plan.md                          # Este arquivo (/speckit.plan)
├── research.md                      # Phase 0: decisões técnicas R0–R9
├── data-model.md                    # Phase 1: entidades, métodos de domínio, DTOs, fluxo e validações
├── quickstart.md                    # Phase 1: guia de validação executável
├── contracts/
│   └── atendimentos-api.yaml        # Contrato OpenAPI 3.1 (v1.1.0: precoPraticado opcional, valorTotal derivado)
└── tasks.md                         # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                            # Inalterado (AuthenticatedUserProvider, DomainOwnershipGuard, handlers globais)
    │   ├── cliente/                                         # Inalterado
    │   ├── catalogo/                                        # Inalterado (somente leitura via ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue)
    │   ├── financeiro/                                      # Inalterado
    │   └── agenda/
    │       ├── entity/
    │       │   ├── Atendimento.java                         # Atualizada: + recalcularValorTotal()
    │       │   ├── ItemAtendimento.java                     # Atualizada: + static registrar(Servico, BigDecimal)
    │       │   └── StatusAtendimento.java                   # Inalterada
    │       ├── repository/                                  # Inalterado
    │       ├── dto/
    │       │   ├── ItemAtendimentoRequest.java              # Atualizado: + precoPraticado opcional (@PositiveOrZero, @Digits(8,2)) + construtor (servicoId)
    │       │   └── (demais DTOs)                            # Inalterados
    │       ├── service/
    │       │   └── AtendimentoService.java                  # Atualizado: criar() orquestra fábrica + recalcularValorTotal, fail-fast antes do save
    │       ├── controller/
    │       │   └── AtendimentoController.java               # Atualizado apenas na documentação OpenAPI (@Operation/@ApiResponse)
    │       └── exception/                                   # Inalterado
    └── test/java/com/br/lfp/jujubas/agenda/
        ├── AtendimentoServiceTest.java                      # Existente [S3-01] (inalterado, deve continuar verde)
        ├── AtendimentoControllerSecurityAndIsolationTest.java  # Existente [S3-01] (inalterado)
        ├── AtendimentoContractAndErrorHandlingTest.java     # Existente [S3-01] (inalterado)
        ├── entity/
        │   └── AtendimentoValorTotalDomainTest.java         # Novo: fábrica de item e soma exata
        ├── service/
        │   └── AtendimentoPrecoPraticadoServiceTest.java    # Novo: múltiplos itens, reajuste de catálogo, fail-fast/rollback, @Transactional
        └── controller/
            └── AtendimentoItensPrecoPraticadoContractTest.java  # Novo: valorTotal ignorado, 400/404, contrato de itens
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e os cinco módulos de domínio; todas as mudanças ficam em `com.br.lfp.jujubas.agenda` seguindo os subpacotes existentes (`entity`, `dto`, `service`, `controller`). Os novos testes espelham exatamente esses subpacotes em `src/test/java/com/br/lfp/jujubas/agenda/`, sem mover as suítes de `[S3-01]`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência ou migration nova.
