# Implementation Plan: Autenticação Stateless, JWT e Isolamento de Domínio por Cabeleireira

**Branch**: `feature/funcoes-iniciais` | **Date**: 2026-12-11 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/002-autenticacao-jwt-isolamento/spec.md`

## Summary

Implementar a camada de autenticação stateless via JWT, proteção padrão de rotas, configuração de CORS parametrizada por ambiente e garantias de isolamento estrito de domínio por cabeleireira (card **[S2-01]**) no Monólito Modular em `backend/`. A solução utiliza `spring-security-oauth2-jose` (Nimbus JOSE+JWT gerenciado pelo BOM do Spring Boot `4.2.0`) com assinatura `HS256` baseada exclusivamente na variável de ambiente `JWT_SECRET`, `BCryptPasswordEncoder`, filtro `JwtAuthenticationFilter` (`OncePerRequestFilter`) com política `SessionCreationPolicy.STATELESS`, tratamento padronizado de erros via Jackson 3 (`tools.jackson.databind.ObjectMapper`), cadastro controlado + provisionamento inicial idempotente por variáveis de ambiente, `AuthenticatedUserProvider` e `DomainOwnershipGuard` encapsulados no módulo `auth`, e repositórios com escopo obrigatório por `usuarioId` nos módulos `cliente`, `catalogo`, `agenda` e `financeiro`.

## Technical Context

**Language/Version**: Java 21  
**Primary Dependencies**: Spring Boot `4.2.0` (`spring-boot-starter-security`, `spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`, `spring-security-oauth2-jose` via BOM), Jackson 3 (`tools.jackson.databind.*`), Lombok, PostgreSQL JDBC Driver, Flyway (`V1__criar_tabelas_iniciais.sql`), `springdoc-openapi-starter-webmvc-ui:3.2.1`  
**Storage**: PostgreSQL (Supabase/Neon), reutilizando integralmente o schema da `V1__criar_tabelas_iniciais.sql` (`usuario` e FKs `usuario_id` + índices existentes em `cliente`, `servico`, `atendimento`, `despesa` e `item_atendimento.atendimento_id`)  
**Testing**: JUnit 5 + Mockito + Spring Security Test + Spring WebMVC Test (`.\mvnw.cmd test`) com chaves HS256 geradas dinamicamente em tempo de teste e suíte dedicada de isolamento multi-cabeleireira  
**Target Platform**: JVM 21 (Docker Linux em produção no Render/Koyeb/Oracle Cloud; Windows PowerShell no desenvolvimento local)  
**Project Type**: Backend web service REST (Monólito Modular Spring Boot em `backend/`)  
**Performance Goals**: Validação stateless sem criação ou consulta de `HttpSession`; verificação de posse aproveitando os índices `idx_*_usuario` já existentes e `getReferenceById` para associação de FK sem `SELECT` redundante  
**Constraints**: Zero segredos, senhas ou chaves JWT hardcoded no código ou em `application.properties`; inicialização fail-fast quando `JWT_SECRET` ausente ou menor que 32 bytes; zero retorno direto de `@Entity` nos controllers; resposta uniforme `401` para falha de login/token e `404 Not Found` (anti-enumeração) em acesso cruzado por ID; preservação estrita dos cinco módulos (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)  
**Scale/Scope**: Módulo `auth` completo (`security`, `dto`, `service`, `controller`, `repository`, `exception`), repositórios com escopo de proprietária nos 4 módulos de negócio (`ClienteRepository`, `ServicoRepository`, `AtendimentoRepository`, `ItemAtendimentoRepository`, `DespesaRepository`), `backend/pom.xml`, `application.properties`, `backend/.env.example` e suíte completa de testes unitários, de segurança/CORS e de isolamento entre cabeleireiras

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio / Regra da Constituição | Avaliação Pré-Phase 0 | Avaliação Pós-Phase 1 | Evidência / Decisão |
|---|---|---|---|
| **1. Custo Operacional Zero & Pragmatismo de MVP** | PASS | PASS | Autenticação JWT própria stateless via `spring-security-oauth2-jose` (0 serviços externos pagos); consultas explícitas `ByUsuarioId` sem abstrações pesadas ou multi-tenancy de schema. |
| **2. Stack Obrigatória (Java 21+, Spring Boot 3+, Spring Security, JPA, Validation, PostgreSQL, Flyway)** | PASS | PASS | Mantém `spring-boot-starter-parent:4.2.0` já presente em `backend/pom.xml` com Java 21, Spring Security, Data JPA, Validation e Flyway PostgreSQL. |
| **3. Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`)** | PASS | PASS | Toda a camada de segurança, JWT, CORS, DTOs e resolução da usuária fica encapsulada em `auth`; cada módulo de negócio recebe apenas seu respectivo `Repository` com escopo `usuarioId`. |
| **3. Flyway + `ddl-auto=validate` + Segredos em `.env`** | PASS | PASS | Nenhuma alteração na `V1__criar_tabelas_iniciais.sql`; `application.properties` mantém `ddl-auto=validate` e lê `JWT_SECRET`, `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS` e provisionamento via `.env`/variáveis de ambiente (documentado em `.env.example`). |
| **4. Autenticação Stateless & Isolamento por Conta (`usuario_id`)** | PASS | PASS | `SessionCreationPolicy.STATELESS`; filtro `Authorization: Bearer <token>`; `AuthenticatedUserProvider` resolve o ID exclusivamente do JWT; `DomainOwnershipGuard` + repositórios filtram todas as operações por `usuarioId` e bloqueiam acesso cruzado com `404`. |
| **4. CORS Explícito (Local + Produção Vercel/Netlify)** | PASS | PASS | `CorsConfigurationSource` parametrizado por `CORS_ALLOWED_ORIGINS`, liberando métodos HTTP necessários e cabeçalho `Authorization` apenas para origens configuradas. |
| **5 & 7. Contrato de API (DTOs) & Códigos Semânticos sem 500** | PASS | PASS | Controllers usam exclusivamente records DTO (`LoginRequest`, `RegisterRequest`, `AuthResponse`, `UsuarioProfileResponse`, `ApiErrorResponse`); `@RestControllerAdvice` e handlers de segurança retornam `400`, `401`, `403`, `404` e `409` consistentes. |

## Project Structure

### Documentation (this feature)

```text
specs/002-autenticacao-jwt-isolamento/
├── plan.md                                  # Este arquivo (/speckit.plan)
├── research.md                              # Saída da Phase 0 (decisões técnicas)
├── data-model.md                            # Saída da Phase 1 (entidades, claims, DTOs, repositórios)
├── quickstart.md                            # Saída da Phase 1 (guia de validação executável)
├── contracts/                               # Saída da Phase 1 (contratos de API e isolamento)
│   ├── auth-api.yaml                        # Contrato OpenAPI 3.1 (/auth/login, /auth/register, /auth/me)
│   └── domain-isolation-contract.md         # Contrato modular auth <-> cliente/catalogo/agenda/financeiro
└── tasks.md                                 # Saída futura (/speckit.tasks - não criado pelo /speckit.plan)
```

### Source Code (repository root)

```text
backend/
├── .env.example                                              # Modelo não-sensível de variáveis de ambiente
├── pom.xml                                                   # + spring-security-oauth2-jose (BOM Spring Boot)
└── src/
    ├── main/
    │   ├── java/com/br/lfp/jujubas/
    │   │   ├── JujubasApplication.java                       # + @ConfigurationPropertiesScan
    │   │   ├── auth/
    │   │   │   ├── entity/
    │   │   │   │   └── Usuario.java                          # Existente (reutilizada)
    │   │   │   ├── repository/
    │   │   │   │   └── UsuarioRepository.java                # findByEmail / existsByEmail
    │   │   │   ├── dto/
    │   │   │   │   ├── LoginRequest.java
    │   │   │   │   ├── RegisterRequest.java
    │   │   │   │   ├── AuthResponse.java
    │   │   │   │   ├── UsuarioProfileResponse.java
    │   │   │   │   └── ApiErrorResponse.java
    │   │   │   ├── exception/
    │   │   │   │   ├── InvalidCredentialsException.java
    │   │   │   │   ├── DuplicateEmailException.java
    │   │   │   │   ├── RegistrationDisabledException.java
    │   │   │   │   ├── DomainResourceNotFoundException.java
    │   │   │   │   └── GlobalSecurityExceptionHandler.java   # @RestControllerAdvice (400/401/403/404/409)
    │   │   │   ├── security/
    │   │   │   │   ├── JwtProperties.java
    │   │   │   │   ├── CorsProperties.java
    │   │   │   │   ├── AuthProperties.java
    │   │   │   │   ├── SeedUserProperties.java
    │   │   │   │   ├── AuthenticatedUserPrincipal.java
    │   │   │   │   ├── AuthenticatedUserProvider.java        # Resolução confiável da profissional logada
    │   │   │   │   ├── DomainOwnershipGuard.java             # Verificação de posse e proteção anti-enumeração
    │   │   │   │   ├── JwtService.java                       # Emissão e validação Nimbus HS256
    │   │   │   │   ├── JwtAuthenticationFilter.java          # OncePerRequestFilter Bearer JWT
    │   │   │   │   ├── RestAuthenticationEntryPoint.java     # 401 JSON via Jackson 3
    │   │   │   │   ├── RestAccessDeniedHandler.java          # 403 JSON via Jackson 3
    │   │   │   │   └── SecurityConfig.java                   # SecurityFilterChain STATELESS + CORS + BCrypt
    │   │   │   ├── service/
    │   │   │   │   ├── AuthService.java                      # Login, registro controlado e /auth/me
    │   │   │   │   └── InitialUserProvisioner.java           # Seed opcional e idempotente via env vars
    │   │   │   └── controller/
    │   │   │       └── AuthController.java                   # POST /auth/login, POST /auth/register, GET /auth/me
    │   │   ├── cliente/
    │   │   │   ├── entity/Cliente.java                       # Existente
    │   │   │   └── repository/ClienteRepository.java         # Consultas com filtro obrigatório por usuarioId
    │   │   ├── catalogo/
    │   │   │   ├── entity/Servico.java                       # Existente
    │   │   │   └── repository/ServicoRepository.java         # Consultas com filtro obrigatório por usuarioId
    │   │   ├── agenda/
    │   │   │   ├── entity/{Atendimento,ItemAtendimento,StatusAtendimento}.java  # Existentes
    │   │   │   └── repository/
    │   │   │       ├── AtendimentoRepository.java            # Consultas por usuarioId
    │   │   │       └── ItemAtendimentoRepository.java        # Consultas via atendimento.usuario.id
    │   │   └── financeiro/
    │   │       ├── entity/Despesa.java                       # Existente
    │   │       └── repository/DespesaRepository.java         # Consultas com filtro obrigatório por usuarioId
    │   └── resources/
    │       ├── application.properties                        # Placeholders de JWT, CORS, Auth e OpenAPI via env
    │       └── db/migration/V1__criar_tabelas_iniciais.sql   # Existente (inalterada)
    └── test/
        └── java/com/br/lfp/jujubas/
            ├── JujubasApplicationTests.java                  # Existente
            ├── domain/DomainEntitiesMappingTest.java         # Existente
            └── auth/
                ├── JwtServiceTest.java                       # Claims, expiração, adulteração e segredo fail-fast
                ├── AuthServiceTest.java                      # Login uniforme, normalização e cadastro controlado
                ├── InitialUserProvisionerTest.java           # Idempotência e omissão sem env vars
                ├── AuthenticatedUserProviderTest.java        # Resolução exclusiva do SecurityContext + OwnershipGuard
                ├── SecurityFilterChainAndCorsTest.java       # Stateless, 401/403, rotas públicas e CORS local/prod
                └── MultiTenantDomainIsolationTest.java       # Isolamento cruzado entre Cabeleireira A e B
```

**Structure Decision**: A implementação mantém integralmente o único projeto Maven em `backend/` e os cinco subpacotes modulares já existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), preservando a convenção de subpacote `entity/` introduzida na entrega `001-entidades-dominio`. Todos os componentes de autenticação, segurança, filtro JWT, CORS, DTOs e resolução/guarda de propriedade ficam encapsulados em `auth`, enquanto cada módulo de negócio recebe exclusivamente seu respectivo `Repository` escopado por `usuarioId` como base imediata para os serviços e endpoints dos próximos cards da Sprint 2.

## Complexity Tracking

Nenhuma violação constitucional identificada. A escolha por `spring-security-oauth2-jose` sobre o `spring-boot-starter-parent:4.2.0` existente mantém 100% de compatibilidade com Jackson 3 e Spring Security 7 sem introduzir dependências conflitantes ou módulos paralelos.
