# Modelo de Dados e Contratos Técnicos: Validação e Bateria de Testes da Semana 2

**Feature**: `005-validacao-testes-semana2` | **Card**: `[S2-04]` | **Data**: 2026-12-15  
**Plano**: [plan.md](./plan.md)

Este documento consolida os artefatos estruturais, contratos de DTOs, matriz de exceções HTTP, esquema de segurança OpenAPI e esquema de variáveis da coleção Postman/Insomnia utilizados na entrega do card **[S2-04]**.

---

## 1. Impacto no Banco de Dados e Migrations Flyway

- **Nenhuma alteração de schema ou migration necessária.**
- As migrations existentes permanecem integralmente preservadas:
  - `V1__criar_tabelas_iniciais.sql` (`usuario`, `cliente`, `servico`, `atendimento`, `item_atendimento`, `despesa`)
  - `V2__adicionar_ativo_cliente.sql` (`cliente.ativo`)
  - `V3__adicionar_ativo_servico.sql` (`servico.ativo`)
- A propriedade `spring.jpa.hibernate.ddl-auto=validate` permanece inalterada.

---

## 2. Configuração OpenAPI 3 / Swagger UI (`OpenApiConfig` e `SecurityConfig`)

- **Localização**: `backend/src/main/java/com/br/lfp/jujubas/auth/security/OpenApiConfig.java`
- **Esquema de Segurança**:
  - Nome do esquema: `bearerAuth` (`OpenApiConfig.BEARER_AUTH_SCHEME`)
  - Tipo: `HTTP`
  - Scheme: `bearer`
  - Bearer Format: `JWT`
- **Grupos / Tags Documentadas**:
  - `Auth`: Autenticação stateless, cadastro controlado e perfil autenticado (`/auth/**`)
  - `Clientes`: Cadastro, busca e gestão de clientes com isolamento por cabeleireira (`/clientes/**`)
  - `Catálogo de Serviços`: Cadastro, filtros e gestão de serviços com isolamento por cabeleireira (`/servicos/**`)
- **Matriz de Exposição por Perfil (`OPENAPI_PUBLIC`)**:

| Variável `OPENAPI_PUBLIC` | `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs`, `/v3/api-docs/**` | `/auth/login`, `/auth/register` | `/auth/me`, `/clientes/**`, `/servicos/**` |
|---|---|---|---|
| `false` (padrão / produção) | Desabilitado no Springdoc + protegido na `SecurityFilterChain` (`401` sem token) | Público (`permitAll`) | Protegido por JWT (`401` sem token válido) |
| `true` (validação local / dev) | Habilitado no Springdoc + liberado na `SecurityFilterChain` (`200`) | Público (`permitAll`) | Protegido por JWT (`401` sem token válido) |

---

## 3. Contrato Canônico de Erros e Mapeamento Global (`GlobalSecurityExceptionHandler`)

Todos os erros tratados retornam `com.br.lfp.jujubas.auth.dto.ApiErrorResponse`:

| Campo | Tipo | Obrigatório | Descrição |
|---|---|---|---|
| `timestamp` | `Instant` (ISO-8601 UTC) | Sim | Momento da ocorrência do erro |
| `status` | `int` | Sim | Código HTTP semântico (`400`, `401`, `403`, `404`, `405`, `409`, `415`) |
| `error` | `string` | Sim | Descrição padrão do status HTTP (`HttpStatus.getReasonPhrase()`) |
| `message` | `string` | Sim | Mensagem segura em português sem stack trace nem detalhes de banco |
| `path` | `string` | Sim | URI da requisição que originou o erro |
| `fieldErrors` | `List<FieldValidationError>` | Sim (pode ser `[]`) | Lista `{ field, message }` para erros de Bean Validation |

### Matriz de Exceções → Status HTTP (Zero `500 Internal Server Error`)

| Exceção / Condição | Origem | Status HTTP | Tratamento |
|---|---|---|---|
| `MethodArgumentNotValidException` | Payload inválido (`@Valid`) | `400 Bad Request` | `GlobalSecurityExceptionHandler` (com `fieldErrors`) |
| `ConstraintViolationException` | Violação de constraint em parâmetro | `400 Bad Request` | `GlobalSecurityExceptionHandler` (novo, com `fieldErrors`) |
| `HttpMessageNotReadableException` | JSON ausente, vazio ou malformado / tipo JSON incompatível | `400 Bad Request` | `GlobalSecurityExceptionHandler` |
| `MethodArgumentTypeMismatchException` | Tipo de parâmetro inválido (ex.: `/clientes/abc`) | `400 Bad Request` | `GlobalSecurityExceptionHandler` (novo global) + handlers de módulo |
| `MissingServletRequestParameterException` | Parâmetro query obrigatório ausente | `400 Bad Request` | `GlobalSecurityExceptionHandler` (novo) |
| `InvalidCredentialsException` / `AuthenticationCredentialsNotFoundException` / JWT ausente, malformado, expirado ou usuário removido | Autenticação inválida | `401 Unauthorized` | `GlobalSecurityExceptionHandler` + `RestAuthenticationEntryPoint` |
| `RegistrationDisabledException` / `AccessDeniedException` | Cadastro desabilitado ou acesso negado | `403 Forbidden` | `GlobalSecurityExceptionHandler` + `RestAccessDeniedHandler` |
| `DomainResourceNotFoundException` | Recurso inexistente, inativo ou de outra cabeleireira | `404 Not Found` | `GlobalSecurityExceptionHandler` |
| `NoResourceFoundException` / `NoHandlerFoundException` | Rota inexistente | `404 Not Found` | `GlobalSecurityExceptionHandler` (novo) |
| `HttpRequestMethodNotSupportedException` | Método HTTP não suportado na rota | `405 Method Not Allowed` | `GlobalSecurityExceptionHandler` (novo) |
| `DuplicateEmailException` / `DataIntegrityViolationException` | E-mail duplicado ou violação de constraint | `409 Conflict` | `GlobalSecurityExceptionHandler` |
| `HttpMediaTypeNotSupportedException` | `Content-Type` não suportado (ex.: `text/plain`) | `415 Unsupported Media Type` | `GlobalSecurityExceptionHandler` (novo) |

---

## 4. Inventário Consolidado de Contratos DTO (Semana 2)

| Módulo | DTO | Campos Públicos (`camelCase`) | Campos Proibidos na Serialização |
|---|---|---|---|
| `auth` | `LoginRequest` | `email`, `senha` | — |
| `auth` | `RegisterRequest` | `nome`, `email`, `senha` | — |
| `auth` | `AuthResponse` | `accessToken`, `tokenType`, `expiresInSeconds`, `usuario` | `senhaHash`, `password` |
| `auth` | `UsuarioProfileResponse` | `id`, `nome`, `email`, `criadoEm` | `senhaHash`, `password` |
| `cliente` | `ClienteRequest` | `nome`, `telefone`, `dataNascimento`, `observacoesGerais` | `usuarioId` (ignorado se enviado) |
| `cliente` | `ClienteResponse` | `id`, `nome`, `telefone`, `dataNascimento`, `observacoesGerais` | `usuario`, `usuarioId`, `ativo` |
| `catalogo` | `ServicoRequest` | `categoria`, `nomeVariacao`, `precoPadrao`, `diasRecorrencia` | `usuarioId` (ignorado se enviado) |
| `catalogo` | `ServicoResponse` | `id`, `categoria`, `nomeVariacao`, `precoPadrao`, `diasRecorrencia` | `usuario`, `usuarioId`, `ativo` |
| `auth` | `ApiErrorResponse` | `timestamp`, `status`, `error`, `message`, `path`, `fieldErrors` | `trace`, `stackTrace`, `exception` |

---

## 5. Esquema de Variáveis da Coleção Postman/Insomnia

Arquivos versionados em `backend/docs/postman/`:
- `software-da-juju-semana2.postman_collection.json`
- `software-da-juju-local.postman_environment.json`

| Variável | Tipo no Template | Preenchimento | Uso |
|---|---|---|---|
| `baseUrl` | `default` | `http://localhost:8080` | URL base local da API |
| `nomeA` | `default` | `Juliana Silva` | Nome sintético da Cabeleireira A |
| `emailA` | `default` | `juju.teste@salao.local` (atualizado com timestamp no `1.3`) | E-mail sintético da Cabeleireira A |
| `senhaA` | `secret` | `TesteSemana2!A` (fixture sintética local) | Senha de teste da Cabeleireira A |
| `nomeB` | `default` | `Carla Souza` | Nome sintético da Cabeleireira B |
| `emailB` | `default` | `carla.teste@salao.local` (atualizado com timestamp no `4.1`) | E-mail sintético da Cabeleireira B |
| `senhaB` | `secret` | `TesteSemana2!B` (fixture sintética local) | Senha de teste da Cabeleireira B |
| `token` | `secret` | Capturado automaticamente no cadastro/login A | Token padrão utilizado nos fluxos de A |
| `tokenA` | `secret` | Capturado automaticamente no cadastro/login A | Token explícito da Cabeleireira A nos testes de isolamento |
| `tokenB` | `secret` | Capturado automaticamente no cadastro/login B | Token explícito da Cabeleireira B nos testes de isolamento |
| `clienteId` | `default` | Capturado no `POST /clientes` (A) | ID encadeado no CRUD de Clientes |
| `clienteIdB` | `default` | Capturado no `POST /clientes` (B) | ID alvo dos testes de bloqueio cruzado |
| `servicoId` | `default` | Capturado no `POST /servicos` (A) | ID encadeado no CRUD de Serviços |
| `servicoIdB` | `default` | Capturado no `POST /servicos` (B) | ID alvo dos testes de bloqueio cruzado |

---

## 6. Estrutura Modular da Bateria de Testes (`src/test/java`)

| Pacote de Teste | Arquivo Existente / Novo | Escopo |
|---|---|---|
| `com.br.lfp.jujubas.auth` | `OpenApiSecurityAndGlobalErrorHandlingTest.java` *(Novo)* | Configuração OpenAPI `bearerAuth`, visibilidade condicionada a `OPENAPI_PUBLIC`, proteção mantida nas rotas de negócio e matriz completa de exceções globais sem `500` |
| `com.br.lfp.jujubas.auth` | `Semana2EndToEndIntegrationTest.java` *(Novo)* | Fluxo integrado multi-controller (`AuthController` + `ClienteController` + `ServicoController`) ponta a ponta, isolamento A vs B, verificação de DTOs e zero `500` |
| `com.br.lfp.jujubas.cliente` | `ClienteContractAndErrorHandlingTest.java` *(Novo)* | Contratos DTO, payloads malformados, tipos inválidos, `405`/`415`, pós-inativação, isolamento A vs B e zero `500` |
| `com.br.lfp.jujubas.catalogo` | `ServicoContractAndErrorHandlingTest.java` *(Novo)* | Contratos DTO, validações monetárias/recorrência, payloads malformados, tipos inválidos, `405`/`415`, pós-inativação, isolamento A vs B e zero `500` |
| `auth`, `cliente`, `catalogo`, `domain` | Suites existentes de `[S2-01]`, `[S2-02]`, `[S2-03]` *(Preservadas)* | Garantir zero regressões |
