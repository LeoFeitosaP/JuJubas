---
description: "Lista de tarefas executáveis para implementação do card [S2-01] — Autenticação Stateless, JWT e Isolamento de Domínio"
---

# Tasks: Autenticação Stateless, JWT e Isolamento de Domínio por Cabeleireira

**Input**: Design documents from `/specs/002-autenticacao-jwt-isolamento/`

**Prerequisites**: `plan.md` (required), `spec.md` (required for user stories), `research.md`, `data-model.md`, `contracts/` (`auth-api.yaml`, `domain-isolation-contract.md`), `quickstart.md`

**Tests**: Testes automatizados unitários, de cadeia de segurança/CORS e de isolamento multi-cabeleireira são obrigatórios neste card (`spec.md` SC-003 e Definition of Done) e integram cada história de usuário.

**Organization**: As tarefas estão organizadas por história de usuário para permitir implementação e validação incremental e independente de cada fatia funcional.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Pode ser executada em paralelo (arquivos distintos, sem dependência de tarefas incompletas)
- **[Story]**: História de usuário correspondente (`US1`, `US2`, `US3`, `US4`, `US5`)
- Caminhos exatos de arquivo incluídos em todas as tarefas

## Path Conventions

- **Código-fonte principal**: `backend/src/main/java/com/br/lfp/jujubas/`
- **Recursos e configuração**: `backend/src/main/resources/` e `backend/.env.example`
- **Testes automatizados**: `backend/src/test/java/com/br/lfp/jujubas/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Dependências JWT, habilitação de propriedades de configuração e placeholders externos sem segredos hardcoded.

- [ ] T001 Adicionar a dependência `org.springframework.security:spring-security-oauth2-jose` (gerenciada pelo BOM do Spring Boot `4.2.0`) em `backend/pom.xml` conforme `specs/002-autenticacao-jwt-isolamento/research.md`
- [ ] T002 [P] Habilitar `@ConfigurationPropertiesScan` na classe principal em `backend/src/main/java/com/br/lfp/jujubas/JujubasApplication.java`
- [ ] T003 [P] Adicionar os placeholders de ambiente (`app.security.jwt.*`, `app.security.cors.*`, `app.security.auth.*`, `app.security.seed.*` sem valores secretos literais) em `backend/src/main/resources/application.properties` e criar o modelo não-sensível `backend/.env.example` conforme `specs/002-autenticacao-jwt-isolamento/quickstart.md`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Núcleo compartilhado de persistência de conta, propriedades externas, exceções, manipulação de JWT e resolução de contexto autenticado que bloqueia todas as histórias.

**⚠️ CRITICAL**: Nenhuma história de usuário pode iniciar implementação antes da conclusão desta fase.

- [ ] T004 [P] Criar `UsuarioRepository` com consultas `findByEmail` e `existsByEmail` em `backend/src/main/java/com/br/lfp/jujubas/auth/repository/UsuarioRepository.java` utilizando os campos definidos em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`Usuario.id`, `Usuario.email`)
- [ ] T005 [P] Criar `JwtProperties` com validação fail-fast na inicialização em `backend/src/main/java/com/br/lfp/jujubas/auth/security/JwtProperties.java` aplicando as definições de `specs/002-autenticacao-jwt-isolamento/data-model.md` (`JwtProperties.secret`, `JwtProperties.expirationMs`)
- [ ] T006 [P] Criar `AuthProperties` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthProperties.java` aplicando as definições de `specs/002-autenticacao-jwt-isolamento/data-model.md` (`AuthProperties.registrationEnabled`, `AuthProperties.openapiPublic`)
- [ ] T007 [P] Criar `AuthenticatedUserPrincipal` implementando `java.security.Principal` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserPrincipal.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md` (`AuthenticatedUserPrincipal.id`, `AuthenticatedUserPrincipal.email`, `AuthenticatedUserPrincipal.nome`)
- [ ] T008 [P] Criar o record `ApiErrorResponse` (e o record aninhado `FieldValidationError`) em `backend/src/main/java/com/br/lfp/jujubas/auth/dto/ApiErrorResponse.java` aplicando os campos definidos em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`ApiErrorResponse.timestamp`, `ApiErrorResponse.status`, `ApiErrorResponse.error`, `ApiErrorResponse.message`, `ApiErrorResponse.path`, `ApiErrorResponse.fieldErrors`)
- [ ] T009 [P] Criar as exceções de domínio e autenticação `InvalidCredentialsException.java`, `DuplicateEmailException.java`, `RegistrationDisabledException.java` e `DomainResourceNotFoundException.java` em `backend/src/main/java/com/br/lfp/jujubas/auth/exception/`
- [ ] T010 Implementar `GlobalSecurityExceptionHandler` (`@RestControllerAdvice` mapeando `400`, `401`, `403`, `404` e `409` para `ApiErrorResponse`) em `backend/src/main/java/com/br/lfp/jujubas/auth/exception/GlobalSecurityExceptionHandler.java` (depende de T008, T009)
- [ ] T011 Implementar `JwtService` com `NimbusJwtEncoder`, `NimbusJwtDecoder` (`MacAlgorithm.HS256`) e `JwtTimestampValidator(Duration.ZERO)` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/JwtService.java` aplicando as claims e regras de `specs/002-autenticacao-jwt-isolamento/data-model.md` (`JwtClaims.sub`, `JwtClaims.email`, `JwtClaims.nome`, `JwtClaims.iss`, `JwtClaims.iat`, `JwtClaims.exp`, `JwtProperties.secret`, `JwtProperties.expirationMs`) (depende de T005)
- [ ] T012 Implementar `AuthenticatedUserProvider` (`getCurrentUser`, `getCurrentUserId`, `getCurrentUserReference`) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/AuthenticatedUserProvider.java` conforme `specs/002-autenticacao-jwt-isolamento/contracts/domain-isolation-contract.md` e `specs/002-autenticacao-jwt-isolamento/data-model.md` (`AuthenticatedUserPrincipal.id`, `AuthenticatedUserPrincipal.email`, `AuthenticatedUserPrincipal.nome`, `Usuario.id`) (depende de T004, T007)

**Checkpoint**: Fundação pronta — a implementação das histórias de usuário pode começar.

---

## Phase 3: User Story 1 - Autenticação Segura da Cabeleireira e Emissão de Credencial de Acesso (Priority: P1) 🎯 MVP

**Goal**: Permitir que a cabeleireira autentique com e-mail e senha recebendo um JWT assinado com expiração configurável e consulte seu próprio perfil básico, rejeitando credenciais inválidas de forma uniforme sem vazar detalhes sensíveis.

**Independent Test**: Validar emissão de JWT com `sub`/`email`/`nome`/`exp` corretos no login válido, resposta uniforme `401` para e-mail inexistente ou senha incorreta sem revelar causa, retorno de `/auth/me` sem `senhaHash` e aprovação completa de `JwtServiceTest` e `AuthServiceTest`.

### Implementation for User Story 1

- [ ] T013 [P] [US1] Criar o record `LoginRequest` em `backend/src/main/java/com/br/lfp/jujubas/auth/dto/LoginRequest.java` aplicando as restrições definidas em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`LoginRequest.email`, `LoginRequest.senha`)
- [ ] T014 [P] [US1] Criar o record `UsuarioProfileResponse` em `backend/src/main/java/com/br/lfp/jujubas/auth/dto/UsuarioProfileResponse.java` aplicando os campos de `specs/002-autenticacao-jwt-isolamento/data-model.md` (`UsuarioProfileResponse.id`, `UsuarioProfileResponse.nome`, `UsuarioProfileResponse.email`, `UsuarioProfileResponse.criadoEm`) e omitindo `Usuario.senhaHash`
- [ ] T015 [P] [US1] Criar o record `AuthResponse` em `backend/src/main/java/com/br/lfp/jujubas/auth/dto/AuthResponse.java` aplicando os campos definidos em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`AuthResponse.accessToken`, `AuthResponse.tokenType`, `AuthResponse.expiresInSeconds`, `AuthResponse.usuario`)
- [ ] T016 [US1] Implementar `AuthService` com fluxo de `login` (normalização de e-mail, verificação BCrypt e exceção uniforme `InvalidCredentialsException`) e `getCurrentProfile` em `backend/src/main/java/com/br/lfp/jujubas/auth/service/AuthService.java` respeitando `specs/002-autenticacao-jwt-isolamento/data-model.md` (`Usuario.nome`, `Usuario.email`, `Usuario.senhaHash`, `Usuario.criadoEm`) (depende de T004, T011, T012, T013, T014, T015)
- [ ] T017 [US1] Implementar `AuthController` com `POST /auth/login` e `GET /auth/me` em `backend/src/main/java/com/br/lfp/jujubas/auth/controller/AuthController.java` conforme `specs/002-autenticacao-jwt-isolamento/contracts/auth-api.yaml` (depende de T016)

### Tests for User Story 1

- [ ] T018 [P] [US1] Escrever testes unitários de emissão, leitura de claims, expiração, adulteração de assinatura, token malformado e validação fail-fast do segredo (com chave HS256 gerada dinamicamente em teste) em `backend/src/test/java/com/br/lfp/jujubas/auth/JwtServiceTest.java`
- [ ] T019 [P] [US1] Escrever testes unitários de `AuthService` (login válido, normalização de e-mail, rejeição uniforme para e-mail inexistente e senha incorreta e projeção de `/auth/me` sem `senhaHash`) em `backend/src/test/java/com/br/lfp/jujubas/auth/AuthServiceTest.java`

**Checkpoint**: User Story 1 funcional e validável de forma independente como núcleo MVP de autenticação.

---

## Phase 4: User Story 2 - Proteção Padrão das Operações de Negócio e Validação Sem Estado (Priority: P1)

**Goal**: Proteger todas as rotas de negócio por padrão com política `SessionCreationPolicy.STATELESS`, validando `Authorization: Bearer <token>` via filtro JWT dedicado e retornando JSON `401`/`403` sem criar sessão.

**Independent Test**: Enviar requisições para endpoints protegidos sem token, com token malformado, assinatura inválida, token expirado e token de conta removida confirmando HTTP `401` em JSON, zero `HttpSession` criada e liberação apenas das rotas públicas configuradas.

### Implementation for User Story 2

- [ ] T020 [P] [US2] Implementar `RestAuthenticationEntryPoint` (HTTP `401` serializado em `ApiErrorResponse` via `tools.jackson.databind.ObjectMapper` do Jackson 3) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/RestAuthenticationEntryPoint.java`
- [ ] T021 [P] [US2] Implementar `RestAccessDeniedHandler` (HTTP `403` serializado em `ApiErrorResponse` via `tools.jackson.databind.ObjectMapper` do Jackson 3) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/RestAccessDeniedHandler.java`
- [ ] T022 [US2] Implementar `JwtAuthenticationFilter` (`OncePerRequestFilter` validando `Authorization: Bearer <token>` via `JwtService`, confirmando existência da conta em `UsuarioRepository` e populando `SecurityContextHolder` com `AuthenticatedUserPrincipal`) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/JwtAuthenticationFilter.java` (depende de T004, T007, T011, T020)
- [ ] T023 [US2] Implementar `SecurityConfig` (`SecurityFilterChain` com `SessionCreationPolicy.STATELESS`, `BCryptPasswordEncoder`, liberação restrita de rotas públicas e `AuthProperties.openapiPublic`, `JwtAuthenticationFilter` e handlers `401`/`403`) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` (depende de T006, T020, T021, T022)

### Tests for User Story 2

- [ ] T024 [US2] Escrever testes de cadeia de segurança (`MockMvc` com `SecurityConfig` e `JwtAuthenticationFilter` reais) validando rotas públicas vs protegidas, política `STATELESS` sem `HttpSession`, e resposta `401` para token ausente, malformado, assinatura inválida, expirado e conta removida em `backend/src/test/java/com/br/lfp/jujubas/auth/SecurityFilterChainAndCorsTest.java`

**Checkpoint**: Todas as rotas de negócio estão protegidas por padrão de forma stateless.

---

## Phase 5: User Story 3 - Isolamento Estrito de Domínio Entre Cabeleireiras (Priority: P1)

**Goal**: Garantir que os módulos `cliente`, `catalogo`, `agenda` e `financeiro` operem exclusivamente sobre registros pertencentes à cabeleireira autenticada extraída do JWT, ignorando IDs de proprietária enviados pelo cliente e bloqueando acesso cruzado com `404 Not Found` (anti-enumeração).

**Independent Test**: Simular duas profissionais autenticadas (Cabeleireira A e Cabeleireira B) interagindo com `Cliente`, `Servico`, `Atendimento` (e `ItemAtendimento`) e `Despesa`, comprovando listagens isoladas, criação ignorando `usuarioId` externo e bloqueio `404` em qualquer leitura/alteração/exclusão cruzada.

### Implementation for User Story 3

- [ ] T025 [P] [US3] Implementar `DomainOwnershipGuard` (`assertOwnedByCurrentUser` e `requireOwned` lançando `DomainResourceNotFoundException` para HTTP `404`) em `backend/src/main/java/com/br/lfp/jujubas/auth/security/DomainOwnershipGuard.java` conforme `specs/002-autenticacao-jwt-isolamento/contracts/domain-isolation-contract.md` (depende de T009, T012)
- [ ] T026 [P] [US3] Criar `ClienteRepository` com métodos filtrados por proprietária (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`) em `backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md`
- [ ] T027 [P] [US3] Criar `ServicoRepository` com métodos filtrados por proprietária (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`) em `backend/src/main/java/com/br/lfp/jujubas/catalogo/repository/ServicoRepository.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md`
- [ ] T028 [P] [US3] Criar `AtendimentoRepository` com métodos filtrados por proprietária (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md`
- [ ] T029 [P] [US3] Criar `ItemAtendimentoRepository` com isolamento indireto via `Atendimento.usuario.id` (`findAllByAtendimentoIdAndAtendimentoUsuarioId`, `findByIdAndAtendimentoUsuarioId`) em `backend/src/main/java/com/br/lfp/jujubas/agenda/repository/ItemAtendimentoRepository.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md`
- [ ] T030 [P] [US3] Criar `DespesaRepository` com métodos filtrados por proprietária (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`) em `backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java` conforme `specs/002-autenticacao-jwt-isolamento/data-model.md`

### Tests for User Story 3

- [ ] T031 [P] [US3] Escrever testes unitários para `AuthenticatedUserProvider` e `DomainOwnershipGuard` (resolução via `SecurityContextHolder`, rejeição sem autenticação e `DomainResourceNotFoundException` em posse divergente) em `backend/src/test/java/com/br/lfp/jujubas/auth/AuthenticatedUserProviderTest.java`
- [ ] T032 [US3] Escrever testes automatizados de isolamento multi-cabeleireira (Cabeleireira A vs B sobre `Cliente`, `Servico`, `Atendimento`/`ItemAtendimento` e `Despesa`, validando listagem filtrada, criação ignorando `usuarioId` enviado pelo cliente e bloqueio `404` anti-enumeração em leitura, edição, conclusão, cancelamento e exclusão cruzada) em `backend/src/test/java/com/br/lfp/jujubas/auth/MultiTenantDomainIsolationTest.java`

**Checkpoint**: O núcleo de segurança e isolamento de domínio (US1 + US2 + US3) está completo e validado.

---

## Phase 6: User Story 4 - Provisionamento e Cadastro Controlado de Múltiplas Profissionais (Priority: P2)

**Goal**: Permitir múltiplas contas independentes de cabeleireiras sem credenciais fixas no código, via cadastro controlado (`POST /auth/register`) e provisionamento inicial opcional e idempotente por variáveis de ambiente.

**Independent Test**: Testar cadastro com normalização de e-mail e hash BCrypt (`201 Created`), rejeição `409 Conflict` em duplicidade case-insensitive, bloqueio `403 Forbidden` quando `AUTH_REGISTRATION_ENABLED=false` e idempotência do `InitialUserProvisioner` em múltiplas execuções.

### Implementation for User Story 4

- [ ] T033 [P] [US4] Criar o record `RegisterRequest` em `backend/src/main/java/com/br/lfp/jujubas/auth/dto/RegisterRequest.java` aplicando as restrições definidas em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`RegisterRequest.nome`, `RegisterRequest.email`, `RegisterRequest.senha`)
- [ ] T034 [P] [US4] Criar `SeedUserProperties` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/SeedUserProperties.java` aplicando os campos definidos em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`SeedUserProperties.nome`, `SeedUserProperties.email`, `SeedUserProperties.senha`)
- [ ] T035 [US4] Adicionar o fluxo `register` em `backend/src/main/java/com/br/lfp/jujubas/auth/service/AuthService.java` e o endpoint `POST /auth/register` em `backend/src/main/java/com/br/lfp/jujubas/auth/controller/AuthController.java` respeitando `AuthProperties.registrationEnabled` (`403`), unicidade de `Usuario.email` normalizado (`409`) e `contracts/auth-api.yaml` (depende de T006, T016, T017, T033)
- [ ] T036 [US4] Implementar `InitialUserProvisioner` (`ApplicationRunner` opcional e idempotente) em `backend/src/main/java/com/br/lfp/jujubas/auth/service/InitialUserProvisioner.java` aplicando `specs/002-autenticacao-jwt-isolamento/data-model.md` (`SeedUserProperties.nome`, `SeedUserProperties.email`, `SeedUserProperties.senha`, `Usuario.email`, `Usuario.senhaHash`) (depende de T004, T023, T034)

### Tests for User Story 4

- [ ] T037 [P] [US4] Expandir `backend/src/test/java/com/br/lfp/jujubas/auth/AuthServiceTest.java` cobrindo cadastro válido, codificação BCrypt, conflito `409` por e-mail duplicado com variação de caixa/espaços e bloqueio `403` quando o cadastro estiver desabilitado
- [ ] T038 [P] [US4] Escrever testes unitários para `InitialUserProvisioner` (criação única idempotente em reinicializações repetidas e no-op quando variáveis de ambiente estiverem ausentes) em `backend/src/test/java/com/br/lfp/jujubas/auth/InitialUserProvisionerTest.java`

**Checkpoint**: Provisionamento e cadastro controlado de múltiplas profissionais validados sem credenciais hardcoded.

---

## Phase 7: User Story 5 - Acesso Seguro a Partir da Aplicação Cliente em Ambiente Local e Produção (Priority: P2)

**Goal**: Habilitar CORS parametrizado exclusivamente por `CORS_ALLOWED_ORIGINS` para origens locais e de produção (Vercel/Netlify), liberando os métodos HTTP necessários e o cabeçalho `Authorization` enquanto bloqueia origens desconhecidas.

**Independent Test**: Simular requisições `OPTIONS` preflight e requisições autenticadas a partir de uma origem autorizada configurada (local e produção) e de uma origem não autorizada, confirmando os cabeçalhos CORS permitidos apenas para origens listadas.

### Implementation for User Story 5

- [ ] T039 [P] [US5] Criar `CorsProperties` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/CorsProperties.java` aplicando as regras definidas em `specs/002-autenticacao-jwt-isolamento/data-model.md` (`CorsProperties.allowedOrigins`)
- [ ] T040 [US5] Registrar o bean `CorsConfigurationSource` parametrizado por `CorsProperties` e integrá-lo ao `SecurityFilterChain` em `backend/src/main/java/com/br/lfp/jujubas/auth/security/SecurityConfig.java` conforme `specs/002-autenticacao-jwt-isolamento/research.md` (Seção 7) (depende de T023, T039)

### Tests for User Story 5

- [ ] T041 [US5] Expandir `backend/src/test/java/com/br/lfp/jujubas/auth/SecurityFilterChainAndCorsTest.java` com testes de preflight `OPTIONS` e requisições autenticadas validando liberação para origens configuradas (local e produção) e bloqueio para origens não autorizadas

**Checkpoint**: Política de CORS local e produção validada ponta a ponta na cadeia do Spring Security.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Cobertura de inicialização completa, execução integral da suíte e auditoria final contra os critérios do card `[S2-01]`.

- [ ] T042 Atualizar `backend/src/test/java/com/br/lfp/jujubas/JujubasApplicationTests.java` injetando segredo HS256 gerado dinamicamente em tempo de teste (zero segredos literais) para manter compatibilidade com `JwtProperties`
- [ ] T043 Executar a suíte completa de testes (`.\mvnw.cmd test` em `backend/`) garantindo aprovação de `DomainEntitiesMappingTest` e de todos os novos testes de autenticação, segurança/CORS e isolamento multi-cabeleireira
- [ ] T044 Executar a auditoria de `specs/002-autenticacao-jwt-isolamento/quickstart.md` (verificação da estrutura modular de 5 pacotes em `backend/src/main/java/com/br/lfp/jujubas`, ausência de segredos literais em `application.properties`/código e validação de inicialização/fluxos HTTP quando conectado ao PostgreSQL)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: Sem dependências — inicia imediatamente.
- **Foundational (Phase 2)**: Depende de Phase 1 — **BLOQUEIA** todas as histórias de usuário (`US1`–`US5`).
- **User Story 1 (Phase 3 - P1)**, **User Story 2 (Phase 4 - P1)**, **User Story 3 (Phase 5 - P1)**: Podem avançar imediatamente após a Phase 2, seguindo a ordem P1 (`US1` → `US2` → `US3`) quando executadas sequencialmente.
- **User Story 4 (Phase 6 - P2)**: Depende da Phase 2 e estende `AuthService` / `AuthController` (criados em `US1`) e `SecurityConfig` (criado em `US2`).
- **User Story 5 (Phase 7 - P2)**: Depende da Phase 2 e acopla `CorsConfigurationSource` ao `SecurityConfig` (`US2`).
- **Polish (Phase 8)**: Depende da conclusão de todas as fases anteriores.

### User Story Dependencies

- **US1 (P1)**: Depende apenas da Phase 2 (Foundational). Entrega o fluxo de login e `/auth/me`.
- **US2 (P1)**: Depende da Phase 2 (Foundational). Ativa a proteção stateless da API sobre o `JwtService` e `UsuarioRepository`.
- **US3 (P1)**: Depende da Phase 2 (`AuthenticatedUserProvider`) para o `DomainOwnershipGuard` e os repositórios de negócio; testes de ponta a ponta (`T032`) se beneficiam da cadeia de segurança (`US2`).
- **US4 (P2)**: Estende `US1` (`AuthService`/`AuthController`) com cadastro controlado e adiciona `InitialUserProvisioner`.
- **US5 (P2)**: Estende `US2` (`SecurityConfig` e `SecurityFilterChainAndCorsTest`) com política de CORS configurável.

### Parallel Opportunities

- **Phase 1**: `T002` e `T003` em paralelo após `T001`.
- **Phase 2**: `T004`, `T005`, `T006`, `T007`, `T008` e `T009` podem ser executadas em paralelo.
- **US1**: `T013`, `T014` e `T015` em paralelo; `T018` e `T019` em paralelo.
- **US2**: `T020` e `T021` em paralelo antes de `T023`.
- **US3**: `T025`, `T026`, `T027`, `T028`, `T029`, `T030` e `T031` podem rodar todas em paralelo.
- **US4**: `T033` e `T034` em paralelo; `T037` e `T038` em paralelo.

---

## Parallel Example: User Story 3 (Isolamento de Domínio)

```bash
# Criar em paralelo a guarda de posse e todos os repositórios filtrados por usuarioId:
Task: "Implementar DomainOwnershipGuard em backend/src/main/java/com/br/lfp/jujubas/auth/security/DomainOwnershipGuard.java"
Task: "Criar ClienteRepository em backend/src/main/java/com/br/lfp/jujubas/cliente/repository/ClienteRepository.java"
Task: "Criar ServicoRepository em backend/src/main/java/com/br/lfp/jujubas/catalogo/repository/ServicoRepository.java"
Task: "Criar AtendimentoRepository em backend/src/main/java/com/br/lfp/jujubas/agenda/repository/AtendimentoRepository.java"
Task: "Criar ItemAtendimentoRepository em backend/src/main/java/com/br/lfp/jujubas/agenda/repository/ItemAtendimentoRepository.java"
Task: "Criar DespesaRepository em backend/src/main/java/com/br/lfp/jujubas/financeiro/repository/DespesaRepository.java"
```

---

## Implementation Strategy

### MVP First (P1 Core: US1 + US2 + US3)

1. Concluir **Phase 1 (Setup)** e **Phase 2 (Foundational)**.
2. Implementar **US1** (login + emissão JWT + `/auth/me`) e validar testes unitários (`T018`, `T019`).
3. Implementar **US2** (filtro JWT + `SecurityFilterChain` stateless) e validar cadeia de segurança (`T024`).
4. Implementar **US3** (`DomainOwnershipGuard` + repositórios escopados nos 4 módulos) e validar isolamento cruzado (`T031`, `T032`).
5. **STOP and VALIDATE**: Ao fim da Phase 5, o núcleo crítico de segurança e isolamento por cabeleireira já está funcional e testado.

### Incremental Delivery (P2 & Polish)

1. Adicionar **US4** (cadastro controlado + `InitialUserProvisioner` idempotente) e rodar `T037`, `T038`.
2. Adicionar **US5** (CORS parametrizado local/produção) e rodar `T041`.
3. Concluir **Phase 8 (Polish)** executando `.\mvnw.cmd test` e a auditoria completa de `quickstart.md`.

---

## Notes

- Todos os arquivos de segurança, filtro JWT, CORS, DTOs e contexto da usuária autenticada devem permanecer encapsulados em `com.br.lfp.jujubas.auth`.
- Nenhum segredo literal (chave `JWT_SECRET`, senha de banco ou senha inicial) deve ser commitado em `application.properties`, migrations ou código-fonte/testes.
- Utilizar exclusivamente `tools.jackson.databind.ObjectMapper` (Jackson 3) nas respostas JSON de `RestAuthenticationEntryPoint` e `RestAccessDeniedHandler` devido ao Spring Boot `4.2.0`.
