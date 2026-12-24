# Implementation Plan: Consulta de Aniversariantes do Dia e da Semana

**Branch**: `feature/funcoes-iniciais` | **Date**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/011-aniversariantes-dia-semana/spec.md`

## Summary

Implementar no backend do Software da Juju (card **[S4-02]**) o endpoint **`GET /clientes/aniversariantes`** de CRM para o Dashboard inicial e atalhos rápidos de WhatsApp, com isolamento estrito por cabeleireira autenticada e zero alterações fora do módulo `cliente`. A solução (ver [research.md](./research.md)) cria `AniversarianteController` (mapeado em `/clientes/aniversariantes` sem conflitar com `/clientes/{id}`), `AniversarianteService` (com `Clock` injetável para testes determinísticos), `PeriodoAniversariante` (`DIA` padrão / `SEMANA` móvel de 7 dias corridos), `InvalidAniversariantePeriodoException`, `AniversarianteResponse` e a projeção `AniversarianteCandidato`, além de uma única query JPQL portável em `ClienteRepository` filtrando `c.usuario.id = :usuarioId`, `c.ativo = true`, `c.dataNascimento IS NOT NULL` e janela de dia/mês via `EXTRACT(MONTH/DAY)` com suporte a virada de mês e de ano. A ordenação cronológica real (`offset ASC`, `nome` case-insensitive ASC, `id` ASC) garante dezembro antes de janeiro na virada de ano. Inclui atualização de `ClienteExceptionHandler`, 3 suítes de testes espelhadas em `cliente/{repository,service,controller}` e nova pasta `09 - Aniversariantes (Dia e Semana)` na collection Postman.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-flyway`, `spring-security-oauth2-jose`), Jackson 3, Lombok, PostgreSQL JDBC, `springdoc-openapi-starter-webmvc-ui:3.2.1` — sem novas dependências em `backend/pom.xml`  
**Storage**: PostgreSQL (Supabase/Neon) via Flyway (`V1`..`V3` inalteradas; `cliente.data_nascimento`, `cliente.ativo` e `idx_cliente_usuario_ativo`), `ddl-auto=validate`, `open-in-view=false`  
**Testing**: JUnit 5 + Mockito (serviço com `Clock.fixed`), inspeção estrutural da `@Query` JPQL (`repository`) e `@WebMvcTest` com `SecurityConfig` e `JwtService` reais (`controller`); `.\mvnw.cmd test` em `backend/`  
**Target Platform**: JVM 21 (Docker Linux em produção; Windows PowerShell no desenvolvimento)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Consulta de aniversariantes concluindo em `< 1 s` (SC-005), em uma única query SQL com projeção leve aproveitando `idx_cliente_usuario_ativo` (sem `N+1` e sem carregar colunas `TEXT`)  
**Constraints**: Alterações de produção e testes restritas a `com.br.lfp.jujubas.cliente` (+ atualização da collection Postman em `backend/docs/postman/`); zero dependências circulares (`cliente -> auth`); `200 OK` (incluindo `[]`); `400 Bad Request` para `periodo` inválido/em branco; `401 Unauthorized` / `403 Forbidden` sem JWT válido; zero `500`; DTO dedicado sem expor `Cliente` ou `Usuario`; zero credenciais hardcoded no Postman  
**Scale/Scope**: 2 arquivos de produção atualizados (`ClienteRepository`, `ClienteExceptionHandler`) + 6 arquivos de produção novos (`PeriodoAniversariante`, `AniversarianteResponse`, `InvalidAniversariantePeriodoException`, `AniversarianteCandidato`, `AniversarianteService`, `AniversarianteController`); 3 novas suítes de teste espelhadas em `cliente/{repository,service,controller}`; 1 collection Postman atualizada (`backend/docs/postman/software-da-juju.postman_collection.json`)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Pré-Phase 0 | Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Zero & Pragmatismo de MVP** | PASS | PASS | Sem novas dependências, sem migration e retorno de `telefone` íntegro pronto para montagem de `wa.me` no frontend (R4, R6). |
| **2. Stack Obrigatória** | PASS | PASS | Java 21, Spring Boot (Web, Data JPA, Security, Validation), PostgreSQL, Flyway — inalterados. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Todos os artefatos coesos exclusivamente em `cliente/` (`dto`, `exception`, `repository`, `service`, `controller`), DAG acíclico (`cliente -> auth`) e testes espelhados em `src/test/java/com/br/lfp/jujubas/cliente/{repository,service,controller}` (R1, R7). |
| **3. Flyway + `ddl-auto=validate` + segredos externos** | PASS | PASS | `V1` e `V2` já disponibilizam `data_nascimento`, `ativo` e `idx_cliente_usuario_ativo`; zero migrations e zero credenciais hardcoded no Postman (R6). |
| **4. Autenticação Stateless & Isolamento (`usuario_id`)** | PASS | PASS | `SecurityConfig` já protege `anyRequest().authenticated()` e libera `GET` no CORS; `AuthenticatedUserProvider` + filtro `c.usuario.id = :usuarioId` na query JPQL (R1, R5). |
| **5. DTOs (sem entidades nos controllers)** | PASS | PASS | `AniversarianteResponse` (record público) e `AniversarianteCandidato` (projeção interna), sem expor `Cliente`, `Usuario`, `ativo` ou `observacoesGerais` (R4, R5). |
| **5. Aniversariantes (dia/mês sem ano + nulos)** | PASS | PASS | Filtragem por `EXTRACT(MONTH/DAY)` ignorando ano, `c.dataNascimento IS NOT NULL` + guarda defensiva no serviço, janela móvel de 7 dias com virada de mês/ano e `29/02` seguro (R3, R5). |
| **7. Validação e HTTP Semântico sem 500** | PASS | PASS | `200 OK` (incluindo `[]`), `400 Bad Request` para `periodo` inválido/em branco (`InvalidAniversariantePeriodoException` em `ClienteExceptionHandler`), `401 Unauthorized` e `403 Forbidden` via `ApiErrorResponse` (R1, R2). |

**Resultado**: todos os gates aprovados antes e depois da Phase 1; nenhuma violação a justificar.

## Project Structure

### Documentation (this feature)

```text
specs/011-aniversariantes-dia-semana/
├── spec.md                                # Especificação funcional (/speckit.specify)
├── checklists/
│   └── requirements.md                    # Checklist de qualidade da especificação (16/16)
├── plan.md                                # Este arquivo (/speckit.plan)
├── research.md                            # Phase 0: decisões técnicas R1–R7
├── data-model.md                          # Phase 1: entidades, enum, projeção, DTO, query JPQL e DAG
├── quickstart.md                          # Phase 1: guia executável de validação
├── contracts/
│   └── aniversariantes-api.yaml           # Contrato OpenAPI 3.1 (GET /clientes/aniversariantes)
└── tasks.md                               # Phase 2 (/speckit.tasks — não criado por este comando)
```

### Source Code (repository root)

```text
backend/
├── docs/
│   └── postman/
│       └── software-da-juju.postman_collection.json             # Atualizado: metadados + pasta 09 (Aniversariantes)
└── src/
    ├── main/java/com/br/lfp/jujubas/
    │   ├── auth/                                                # Inalterado (JWT, SecurityConfig, AuthenticatedUserProvider, ApiErrorResponse)
    │   ├── catalogo/                                            # Inalterado
    │   ├── agenda/                                              # Inalterado
    │   ├── financeiro/                                          # Inalterado
    │   └── cliente/
    │       ├── dto/
    │       │   ├── PeriodoAniversariante.java                   # Novo: enum DIA/SEMANA com parsing validado fromParam
    │       │   └── AniversarianteResponse.java                  # Novo: record plano com id, nome, telefone, dataNascimento, diaAniversario, aniversarioHoje
    │       ├── exception/
    │       │   ├── InvalidAniversariantePeriodoException.java   # Novo: exceção 400 para periodo inválido/em branco
    │       │   └── ClienteExceptionHandler.java                 # Atualizado: assignableTypes += AniversarianteController.class + handler 400
    │       ├── repository/
    │       │   ├── AniversarianteCandidato.java                 # Novo: record de projeção JPQL leve
    │       │   └── ClienteRepository.java                       # Atualizado: + findCandidatosAniversariantes(...)
    │       ├── service/
    │       │   └── AniversarianteService.java                   # Novo: janela DIA/SEMANA, viradas de mês/ano, ordenação cronológica e Clock
    │       └── controller/
    │           └── AniversarianteController.java                # Novo: GET /clientes/aniversariantes
    └── test/java/com/br/lfp/jujubas/cliente/
        ├── (suítes existentes Semana 2)                         # Inalteradas e mantidas verdes
        ├── repository/
        │   └── AniversarianteQueryContractTest.java             # Novo: contrato estrutural da @Query JPQL
        ├── service/
        │   └── AniversarianteServiceTest.java                   # Novo: Clock.fixed, virada mês/ano, 29/02, nulos, ordenação e 400
        └── controller/
            └── AniversarianteContractTest.java                  # Novo: GET /clientes/aniversariantes (200/[]/400/401/isolamento/precedência)
```

**Structure Decision**: Preserva o projeto Maven único em `backend/` e a separação nos cinco domínios do Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`). Todos os artefatos de produção e testes concentram-se em `com.br.lfp.jujubas.cliente` (com testes espelhados em `src/test/java/com/br/lfp/jujubas/cliente/{repository,service,controller}`), garantindo zero dependências circulares, mais a atualização da collection Postman versionada em `backend/docs/postman/software-da-juju.postman_collection.json`.

## Complexity Tracking

Nenhuma violação constitucional identificada; nenhuma dependência, migration ou abstração extra.
