# Pesquisa Técnica (Phase 0): Autenticação Stateless, JWT e Isolamento de Domínio

**Feature**: `002-autenticacao-jwt-isolamento` | **Data**: 2026-12-11 | **Plano**: [plan.md](./plan.md)

Este documento consolida todas as decisões técnicas da Fase 0 para implementar o card **[S2-01]** no backend em `backend/` (Java 21 + Spring Boot `4.2.0` + PostgreSQL + Flyway), preservando integralmente o Monólito Modular (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`).

---

## 1. Biblioteca JWT Compatível com Spring Boot `4.2.0` e Jackson 3

- **Decision**: Adicionar `org.springframework.security:spring-security-oauth2-jose` em `backend/pom.xml` (versão gerenciada pelo BOM do `spring-boot-starter-parent:4.2.0`) e implementar `JwtService` com `NimbusJwtEncoder`, `NimbusJwtDecoder`, `MacAlgorithm.HS256` e `ImmutableSecret`, acoplado a um `JwtAuthenticationFilter` explícito que estende `OncePerRequestFilter`.
- **Rationale**: O Spring Boot `4.2.0` utiliza **Spring Security 7** e **Jackson 3** (`tools.jackson.databind.*`). O `spring-security-oauth2-jose` traz `nimbus-jose-jwt` com suporte nativo e gerenciado pelo próprio BOM do Spring Boot, sem conflito entre Jackson 2 (`com.fasterxml.jackson.*`) e Jackson 3. Além disso, usar `JwtEncoder`/`JwtDecoder` diretamente dentro do módulo `auth` (em vez de habilitar toda a autoconfiguração de `spring-boot-starter-oauth2-resource-server`) evita filtros implícitos ou semânticas OAuth2 indesejadas, permite aplicar `JwtTimestampValidator(Duration.ZERO)` para rejeição determinística na expiração exata e permite validar na mesma etapa se a usuária ainda existe no banco.
- **Alternatives considered**:
  - *JJWT (`io.jsonwebtoken:jjwt-*`)*: requer adicionar 3 artefatos externos fora do BOM e usa `jjwt-jackson` baseado em Jackson 2, exigindo configuração extra de serializador para Jackson 3.
  - *Auth0 `java-jwt`*: também depende de Jackson 2 (`com.fasterxml.jackson.databind`) e fica fora do gerenciamento de versões do Spring Boot.
  - *`spring-boot-starter-oauth2-resource-server`*: traz autoconfiguração voltada a OAuth2/OIDC e `JwtAuthenticationConverter` padrão com claims `scope`/`scp`, adicionando complexidade e comportamento implícito desnecessário para emissão e validação própria HS256.

---

## 2. Algoritmo e Política de Hash de Senha

- **Decision**: Declarar `PasswordEncoder` como bean utilizando `BCryptPasswordEncoder` (força padrão `10`) na configuração de segurança do módulo `auth`. Toda senha recebida no cadastro ou provisionamento inicial é codificada antes da persistência em `Usuario.senhaHash`, e nenhuma resposta, log ou `toString()` expõe a senha em texto puro nem o hash BCrypt.
- **Rationale**: BCrypt é o padrão recomendado pelo Spring Security e atende diretamente ao requisito de armazenamento criptográfico unidirecional irreversível com salt automático por usuário, mantendo compatibilidade com o campo `senha_hash VARCHAR(255)` da migration V1 e o `@ToString(exclude = "senhaHash")` já existente em `Usuario.java`.
- **Alternatives considered**:
  - *Argon2 (`Argon2PasswordEncoder`)*: exige dependência nativa/BouncyCastle adicional (`org.bouncycastle:bcprov-jdk18on`) sem ganho relevante para o MVP.
  - *`DelegatingPasswordEncoder`*: adiciona prefixo `{bcrypt}` desnecessário frente ao uso uniforme e exclusivo de `BCryptPasswordEncoder` desde a primeira versão.

---

## 3. Cadeia Spring Security Stateless e Tratamento Semântico de Erros (`401` / `403` / `404` / `409`)

- **Decision**: Configurar um `SecurityFilterChain` com:
  - CSRF desabilitado (`csrf.disable()`), pois a API é totalmente stateless com Bearer token no cabeçalho `Authorization` (sem cookies de sessão);
  - CORS habilitado (`cors(Customizer.withDefaults())`) conectado ao bean `CorsConfigurationSource`;
  - Política de sessão `SessionCreationPolicy.STATELESS`;
  - `httpBasic(AbstractHttpConfigurer::disable)` e `formLogin(AbstractHttpConfigurer::disable)`;
  - Registro explícito de `JwtAuthenticationFilter` antes de `UsernamePasswordAuthenticationFilter`;
  - Liberação pública restrita a `HttpMethod.OPTIONS /**`, `POST /auth/login`, `POST /auth/register` (sujeito à chave de ambiente `AUTH_REGISTRATION_ENABLED`) e, **somente quando `OPENAPI_PUBLIC=true`**, os caminhos do Swagger/OpenAPI (`/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`); todas as demais rotas exigem autenticação (`anyRequest().authenticated()`);
  - `RestAuthenticationEntryPoint` (HTTP `401 Unauthorized`) e `RestAccessDeniedHandler` (HTTP `403 Forbidden`) padronizando respostas JSON com `ApiErrorResponse` serializado via **`tools.jackson.databind.ObjectMapper`** (Jackson 3 do Spring Boot 4.2.0).
- **Rationale**: Garante proteção por padrão (*deny-by-default*), zero criação de `HttpSession`, respostas JSON previsíveis e alinhadas à Constituição (Seção 7), além de prevenir erros de compilação ao usar o pacote correto do Jackson 3 (`tools.jackson.databind.ObjectMapper`) presente no Spring Boot `4.2.0`.
- **Alternatives considered**:
  - *Deixar o `AuthenticationEntryPoint` padrão do Spring Security*: retorna `403 Forbidden` vazio em alguns cenários sem credencial, confundindo clientes web (que redirecionam para `/login` em `401`) e não padroniza o payload `ApiErrorResponse`.
  - *Usar `com.fasterxml.jackson.databind.ObjectMapper`*: incompatível com o Jackson 3 padrão do Spring Boot `4.2.0`.

---

## 4. Estrutura de Claims JWT e Validação Fail-Fast do Segredo na Inicialização

- **Decision**:
  - Assinar tokens com HMAC-SHA256 (`HS256`) utilizando o segredo lido exclusivamente da variável de ambiente `JWT_SECRET` (via `JwtProperties`, sem valor padrão no `application.properties` nem no código-fonte).
  - Validar o segredo na inicialização (`@PostConstruct` / validador de propriedades): recusar o boot (`IllegalStateException`) se `JWT_SECRET` estiver ausente, vazio ou com menos de `32` bytes em UTF-8 (`256` bits, mínimo exigido para `HS256`).
  - Claims emitidas:
    - `sub`: `String.valueOf(usuario.getId())` (identificador imutável da cabeleireira);
    - `email`: e-mail normalizado da profissional;
    - `nome`: nome de exibição da profissional;
    - `iss`: `"jujubas-api"`;
    - `iat`: instante de emissão;
    - `exp`: `iat + JWT_EXPIRATION_MS` (padrão configurável `86400000` ms = 24 horas).
  - No `JwtAuthenticationFilter`: se o cabeçalho `Authorization` estiver ausente ou não começar com `Bearer `, seguir a cadeia sem autenticar (permitindo rotas públicas e acionando `401` nas protegidas). Se começar com `Bearer `, decodificar e validar assinatura/expiração/issuer/`sub` numérico; confirmar existência do usuário em `UsuarioRepository.findById(userId)` (tratando o edge case de conta removida após emissão do token); em qualquer falha, limpar `SecurityContextHolder` e delegar ao `RestAuthenticationEntryPoint` (`401`).
- **Rationale**: Usar `usuario.id` numérico em `sub` desacopla a identidade de eventual alteração de e-mail, atende à consulta de perfil e ownership sem depender de sessão, e a checagem fail-fast garante que nenhum ambiente suba com chave fraca ou hardcoded.
- **Alternatives considered**:
  - *Usar e-mail como `sub`*: acopla tokens emitidos à mutabilidade do e-mail e obriga busca por string em toda requisição.
  - *Confiar apenas nas claims sem checar existência da `Usuario`*: permitiria acesso com token válido mesmo após exclusão da conta no banco.

---

## 5. Provisionamento e Cadastro Controlado de Múltiplas Profissionais

- **Decision**: Combinar dois mecanismos complementares sem credenciais fixas no código:
  1. **Endpoint `POST /auth/register`**: habilitado via `AUTH_REGISTRATION_ENABLED` (default `true` em desenvolvimento, podendo ser definido como `false` em produção restrita — retornando `403 Forbidden` quando desabilitado). Recebe `RegisterRequest(nome, email, senha)`, normaliza o e-mail (`trim().toLowerCase(Locale.ROOT)`), valida unicidade (`409 Conflict` se já existir), aplica `BCryptPasswordEncoder` e retorna `201 Created` com `AuthResponse` (token JWT + dados básicos do perfil).
  2. **Provisionamento inicial opcional e idempotente (`InitialUserProvisioner` via `ApplicationRunner`)**: lê `AUTH_INITIAL_NAME`, `AUTH_INITIAL_EMAIL` e `AUTH_INITIAL_PASSWORD` (opcionais). Somente se todos estiverem preenchidos, verifica `usuarioRepository.existsByEmail(emailNormalizado)` e cria a conta uma única vez com senha BCrypt, sem sobrescrever contas existentes e sem falhar se as variáveis estiverem vazias.
- **Rationale**: Permite que ambientes locais, testes automatizados e o deploy de produção criem ou provisionem múltiplas contas independentes de cabeleireiras sem nenhum usuário/senha hardcoded no código-fonte nem na migration SQL.
- **Alternatives considered**:
  - *Seed SQL na migration Flyway com senha fixa*: violaria a restrição de não versionar credenciais/senhas no código-fonte.
  - *Papel `ADMIN` separado para criar cabeleireiras*: adicionaria complexidade de RBAC fora do escopo do MVP (todas as usuárias são profissionais donas do próprio domínio).

---

## 6. Arquitetura de Isolamento de Domínio (Ownership / Tenant Lógico)

- **Decision**: Implementar o isolamento em três camadas cooperantes:
  1. **Resolução centralizada no módulo `auth`**:
     - `AuthenticatedUserPrincipal(Long id, String email, String nome)` armazenado como principal no `SecurityContextHolder`;
     - `AuthenticatedUserProvider` (`auth.security`): expõe `getCurrentUser()`, `getCurrentUserId()` e `getCurrentUserReference()` (via `usuarioRepository.getReferenceById(id)` sem `SELECT` extra quando necessário apenas para FK). Sempre lê exclusivamente do `SecurityContextHolder`, ignorando qualquer ID externo enviado em body/query params;
     - `DomainOwnershipGuard` (`auth.security`): expõe `assertOwnedByCurrentUser(Long ownerUserId, String resourceName)` e `requireOwned(Optional<T> resource, String resourceName)`, lançando `DomainResourceNotFoundException` (mapeada no `@RestControllerAdvice` para **HTTP `404 Not Found`**).
  2. **Repositórios com escopo obrigatório de proprietária nos 4 módulos de negócio**:
     - `cliente.repository.ClienteRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`);
     - `catalogo.repository.ServicoRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`);
     - `agenda.repository.AtendimentoRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`);
     - `agenda.repository.ItemAtendimentoRepository` (isolamento indireto via `Atendimento.usuario.id`: `findAllByAtendimentoIdAndAtendimentoUsuarioId`, `findByIdAndAtendimentoUsuarioId`);
     - `financeiro.repository.DespesaRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`).
  3. **Schema e Migrations**: Nenhuma nova migration Flyway (`V2`) é necessária neste card, pois `V1__criar_tabelas_iniciais.sql` já cria `usuario`, `usuario_id NOT NULL` em `cliente`, `servico`, `atendimento` e `despesa`, `atendimento_id NOT NULL` em `item_atendimento`, `UNIQUE (email)` em `usuario` e os índices `idx_cliente_usuario`, `idx_servico_usuario`, `idx_atendimento_usuario`, `idx_despesa_usuario`. A normalização obrigatória do e-mail para minúsculas na camada de serviço garante unicidade case-insensitive no uso normal da aplicação.
- **Rationale**: A combinação de consultas filtradas por `usuarioId` nos repositórios + `AuthenticatedUserProvider` + `DomainOwnershipGuard` retornando `404 Not Found` para recursos de outra profissional impede simultaneamente vazamento de dados e enumeração de IDs, além de fornecer aos cards subsequentes da Sprint 2 um contrato único e idiomático.
- **Alternatives considered**:
  - *Retornar `403 Forbidden` para ID pertencente a outra cabeleireira*: permite que um atacante descubra quais IDs existem no banco (enumeração de recursos); `404 Not Found` é a escolha explicitamente prevista no escopo do card e na especificação.
  - *Hibernate `@Filter` global por `usuario_id`*: adiciona acoplamento de sessão/AspectJ sobre `EntityManager` e tende a falhar silenciosamente em `findById` / JPQL / queries nativas; consultas explícitas `ByUsuarioId` + `DomainOwnershipGuard` são simples, auditáveis e compatíveis com o pragmatismo da Constituição.

---

## 7. Configuração de CORS por Variável de Ambiente

- **Decision**: Declarar `CorsProperties` vinculada a `CORS_ALLOWED_ORIGINS` (lista separada por vírgulas em `application.properties`, suportando origens locais como `http://localhost:5173` e origens de produção na Vercel/Netlify). Registrar bean `CorsConfigurationSource` no módulo `auth` configurando `UrlBasedCorsConfigurationSource` para `/**` com:
  - `allowedOrigins` (ou `allowedOriginPatterns` somente quando padrões explícitos forem informados, nunca `*` combinado com credenciais);
  - Métodos: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`;
  - Cabeçalhos permitidos: `Authorization`, `Content-Type`, `Accept`, `Origin`, `X-Requested-With`;
  - Cabeçalhos expostos: `Authorization`;
  - `allowCredentials(false)` por padrão para fluxo pure Bearer token (ou configurável sem wildcard aberto), `maxAge(3600L)`.
- **Rationale**: Garante que o frontend React/Vite local e o PWA publicado em HTTPS façam requisições preflight (`OPTIONS`) e autenticadas (`Authorization: Bearer ...`) sem bloqueio de navegador, enquanto origens não listadas em `CORS_ALLOWED_ORIGINS` são rejeitadas pelo Spring Security antes mesmo do processamento de negócio.
- **Alternatives considered**:
  - *`@CrossOrigin("*")` nos controllers*: expõe todos os domínios e não cobre respostas de erro de segurança geradas pelos filtros antes do `DispatcherServlet`.

---

## 8. Estratégia de Testes Automatizados Sem Segredos Hardcoded

- **Decision**: Estruturar a suíte de testes automatizados no `backend/src/test/java/com/br/lfp/jujubas/auth/` em três níveis executáveis offline via `.\mvnw.cmd test` (e com geração dinâmica de chave HS256 em tempo de execução para não armazenar segredos literais nem nos testes):
  1. **Testes Unitários**: `JwtServiceTest` (emissão, leitura de claims, rejeição de token expirado/adulterado/malformado, validação fail-fast de segredo fraco/ausente), `AuthServiceTest` (login válido/inválido uniforme, normalização de e-mail, registro duplicado/desabilitado), `AuthenticatedUserProviderTest`, `DomainOwnershipGuardTest` e `InitialUserProvisionerTest` (idempotência e omissão quando variáveis não definidas).
  2. **Testes da Cadeia de Segurança & CORS (`@WebMvcTest` / `MockMvc` com `SecurityConfig`, `JwtAuthenticationFilter` e `JwtService` reais)**: validação de `POST /auth/login` (`200`/`401`/`400`), `POST /auth/register` (`201`/`403`/`409`), `GET /auth/me` (`200`/`401`), ausência de criação de `HttpSession` (`STATELESS`), bloqueio `401` para token ausente/malformado/assinatura inválida/expirado/conta removida, e validação de preflight/requisição CORS para origem permitida vs não permitida.
  3. **Testes de Isolamento Multi-Cabeleireira**: usando repositórios reais/mockados e um controller de verificação em `src/test/java` protegido pela cadeia real do Spring Security, comprovar ponta a ponta que a Cabeleireira A e a Cabeleireira B operam apenas seus próprios `Cliente`, `Servico`, `Atendimento`/`ItemAtendimento` e `Despesa`, que criações ignoram `usuarioId` enviado pelo cliente e que acessos cruzados por ID retornam `404 Not Found`.
- **Rationale**: Como `JujubasApplicationTests` usa `@SpringBootTest` completo (dependendo de `DATABASE_URL`), garantir cobertura completa da camada de segurança e isolamento por cabeleireira via testes unitários e de camada web/segurança em `auth/` garante execução rápida, determinística e independente de banco externo no CI/local, mantendo compatibilidade total com `.\mvnw.cmd test` (com verificação integrada contra PostgreSQL documentada no `quickstart.md`).
- **Alternatives considered**:
  - *Exigir Testcontainers Docker em todos os testes unitários*: o ambiente local Windows pode não ter Docker ativo para todo ciclo de `test`, além de tornar os testes desnecessariamente lentos para verificação de filtro JWT, CORS e regras de ownership.
