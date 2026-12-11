# Implementation Plan: Entidades de Domínio do Software da Juju

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-11 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-entidades-dominio/spec.md`

## Summary

Implementar as 6 entidades JPA de domínio (`Usuario`, `Cliente`, `Servico`, `Atendimento`, `ItemAtendimento`, `Despesa`) e a enumeração `StatusAtendimento` nos cinco pacotes modulares do backend (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), garantindo aderência estrita aos cards SDD `[S1-03]`, `[S1-04]` e `[S1-05]`, precisão monetária com `BigDecimal(10, 2)`, datas com `LocalDate`/`LocalDateTime`, carregamento preguiçoso (`FetchType.LAZY`) em todos os relacionamentos `@ManyToOne`, composição bidirecional com `orphanRemoval = true` em `Atendimento.itens`, ajuste de `application.properties` (`spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`) e regularização da migration Flyway `V1__criar_tabelas_iniciais.sql` para aprovação na validação automática de schema.

## Technical Context

**Language/Version**: Java 21
**Primary Dependencies**: Spring Boot 4.2.0 (`spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`, `flyway-database-postgresql`, `spring-boot-starter-validation`), Lombok, PostgreSQL JDBC Driver
**Storage**: PostgreSQL gerenciado na nuvem (Supabase ou Neon), versionado via Flyway (`V1__criar_tabelas_iniciais.sql`)
**Testing**: JUnit 5 + Spring Boot Test (`spring-boot-starter-data-jpa-test`, `spring-boot-starter-validation-test`, `spring-boot-starter-flyway-test`) via Maven Wrapper (`backend/mvnw.cmd`)
**Target Platform**: JVM (Linux em container Docker na produção; Windows PowerShell no desenvolvimento local)
**Project Type**: Web service backend (Monólito Modular Spring Boot — entrega atual restrita à camada de entidades de domínio)
**Performance Goals**: Zero carregamento ávido (`EAGER`) em associações `@ManyToOne`; índices dedicados por conta (`idx_cliente_usuario`, `idx_servico_usuario`, `idx_atendimento_usuario`, `idx_despesa_usuario`) na migration V1
**Constraints**: `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, `BigDecimal` com `precision = 10, scale = 2` para valores monetários, `LocalDate`/`LocalDateTime` para datas, sem `@Lob` em colunas `TEXT`, zero Controllers/Services/Repositories nesta entrega e zero segredos commitados no código
**Scale/Scope**: 6 entidades JPA (`Usuario`, `Cliente`, `Servico`, `Atendimento`, `ItemAtendimento`, `Despesa`), 1 enum (`StatusAtendimento`), 5 pacotes de domínio (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), 1 ajuste em `application.properties` e 1 regularização da migration V1

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Modelagem enxuta sem herança complexa, DTOs prematuros ou dependências pagas; utiliza PostgreSQL + Flyway + Spring Data JPA padrão. |
| **2. Stack Obrigatória (Java 21+, Spring Boot 3+, JPA, Validation, PostgreSQL, Flyway)** | PASS | PASS | `backend/pom.xml` já usa Java 21, `spring-boot-starter-parent:4.2.0` (compatível com Spring Boot 3+ e Jakarta EE), `data-jpa`, `validation`, `flyway-database-postgresql` e `postgresql`. |
| **3. Monólito Modular por Pacotes de Domínio** | PASS | PASS | Classes alocadas exatamente nos pacotes existentes `auth`, `cliente`, `catalogo`, `agenda` e `financeiro` sob `com.br.lfp.jujubas`. |
| **3. Flyway + `ddl-auto=validate` + Segredos em `.env`** | PASS | PASS | `application.properties` mantém `ddl-auto=validate` e leitura de `${DATABASE_URL}`, `${DATABASE_USER}`, `${DATABASE_PASSWORD}` via `.env`; migration V1 será regularizada em `V1__criar_tabelas_iniciais.sql`. |
| **4. Isolamento por Conta (`usuario_id`)** | PASS | PASS | Todas as entidades raiz (`Cliente`, `Servico`, `Atendimento`, `Despesa`) possuem associação obrigatória `@ManyToOne(fetch = FetchType.LAZY, optional = false)` para `Usuario`. |
| **5. Precisão Monetária (`BigDecimal` / `NUMERIC(10,2)`) e Temporal (`LocalDate` / `LocalDateTime`)** | PASS | PASS | Todos os atributos monetários usam `BigDecimal(10, 2)`; datas puras usam `LocalDate` e datas com horário usam `LocalDateTime`. |
| **5. Histórico (`ItemAtendimento`) e Ciclo de Vida (`StatusAtendimento`)** | PASS | PASS | `ItemAtendimento.precoPraticado` congela o preço histórico; `StatusAtendimento` restringe a `AGENDADO`, `CONCLUIDO`, `CANCELADO`; `data_nascimento` opcional compatível com aniversariantes nulos. |

## Project Structure

### Documentation (this feature)

```text
specs/001-entidades-dominio/
├── plan.md              # Este arquivo (/speckit.plan)
├── research.md          # Saída da Phase 0 (decisões técnicas)
├── data-model.md        # Saída da Phase 1 (entidades, relacionamentos, validações)
├── quickstart.md        # Saída da Phase 1 (guia de validação executável)
└── tasks.md             # Saída futura (/speckit.tasks - não criado pelo /speckit.plan)
```

*(Observação: o diretório `contracts/` foi intencionalmente omitido porque esta especificação não expõe endpoints HTTP, APIs externas ou interfaces de CLI — `FR-015` e `SC-006`.)*

### Source Code (repository root)

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/br/lfp/jujubas/
    │   │   ├── JujubasApplication.java
    │   │   ├── auth/
    │   │   │   └── Usuario.java
    │   │   ├── cliente/
    │   │   │   └── Cliente.java
    │   │   ├── catalogo/
    │   │   │   └── Servico.java
    │   │   ├── agenda/
    │   │   │   ├── StatusAtendimento.java
    │   │   │   ├── Atendimento.java
    │   │   │   └── ItemAtendimento.java
    │   │   └── financeiro/
    │   │       └── Despesa.java
    │   └── resources/
    │       ├── application.properties
    │       └── db/migration/
    │           └── V1__criar_tabelas_iniciais.sql
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java
            └── domain/
                └── DomainEntitiesMappingTest.java
```

**Structure Decision**: A implementação utiliza exclusivamente o projeto Maven já existente em `backend/` (Monólito Modular Spring Boot), povoando os cinco subpacotes de domínio pré-criados (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), ajustando `backend/src/main/resources/application.properties` (`spring.jpa.open-in-view=false`) e regularizando o arquivo `V1__criar_tabelas_iniciais.sql` em `backend/src/main/resources/db/migration/`. Nenhuma camada de `Controller`, `Service` ou `Repository` é criada neste plano.

## Complexity Tracking

Nenhuma violação constitucional identificada. A versão `4.2.0` do `spring-boot-starter-parent` já inicializada em `backend/pom.xml` é retrocompatível com todas as APIs Jakarta Persistence, Jakarta Validation e Flyway exigidas pela Constituição, evitando um downgrade artificial sem valor técnico.
