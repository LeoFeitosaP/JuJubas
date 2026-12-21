# Pesquisa Técnica e Decisões de Arquitetura: Validação e Bateria de Testes dos Fluxos da Semana 2

**Feature**: `005-validacao-testes-semana2` | **Card**: `[S2-04]` | **Data**: 2026-12-15  
**Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas da Phase 0 para implementar a documentação interativa OpenAPI/Swagger UI, a coleção versionada Postman/Insomnia, a revisão do tratamento global de exceções e a bateria automatizada de testes integrados da Semana 2 no backend do **Software da Juju**, respeitando a [constitution.md](../../.specify/memory/constitution.md) e os contratos estabelecidos em `[S2-01]`, `[S2-02]` e `[S2-03]`.

---

## 1. Documentação Interativa OpenAPI 3 / Swagger UI e Controle de Exposição

- **Decision**: Reutilizar a dependência `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1` já declarada em `backend/pom.xml` (zero novas dependências no Maven). Criar `OpenApiConfig` dentro de `com.br.lfp.jujubas.auth.security` definindo metadados `OpenAPI` (`Info` com título, versão e descrição do MVP da Semana 2) e o `SecurityScheme` `bearerAuth` do tipo `SecurityScheme.Type.HTTP` (`scheme = "bearer"`, `bearerFormat = "JWT"`). Em `backend/src/main/resources/application.properties`, adicionar:
  - `springdoc.api-docs.enabled=${OPENAPI_PUBLIC:false}`
  - `springdoc.swagger-ui.enabled=${OPENAPI_PUBLIC:false}`
  - `springdoc.swagger-ui.persist-authorization=true`
  Na `SecurityConfig`, manter o bloqueio por `authProperties.openapiPublic()` e incluir `"/v3/api-docs"` além de `"/v3/api-docs/**"`, `"/swagger-ui/**"`, `"/swagger-ui.html"` quando `openapiPublic` for `true`.
- **Rationale**:
  - A dependência `springdoc-openapi-starter-webmvc-ui:3.2.1` já está presente no `pom.xml` e compatível com Spring Boot `4.2.0`.
  - A combinação de `springdoc.api-docs.enabled=${OPENAPI_PUBLIC:false}` + `springdoc.swagger-ui.enabled=${OPENAPI_PUBLIC:false}` com o filtro `SecurityConfig` garante **defesa em profundidade**: quando `OPENAPI_PUBLIC=false` (padrão seguro de produção), a documentação nem sequer é gerada/exposta; quando `OPENAPI_PUBLIC=true` (desenvolvimento/validação local), apenas as rotas do Swagger UI e `/v3/api-docs` ficam públicas, mantendo `/auth/me`, `/clientes/**` e `/servicos/**` estritamente protegidos por JWT.
  - Posicionar `OpenApiConfig` em `com.br.lfp.jujubas.auth.security` preserva integralmente o Monólito Modular nos cinco domínios existentes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`), sem criar pacote raiz extra (`config/` ou `shared/`).
- **Alternatives considered**:
  - *Criar um novo pacote raiz `com.br.lfp.jujubas.config`*: rejeitada para respeitar estritamente a separação de pastas nos cinco domínios exigida pela Constituição e pelas restrições do card `[S2-04]`.
  - *Deixar `springdoc` sempre habilitado e proteger apenas via `SecurityConfig`*: rejeitada porque em produção (`OPENAPI_PUBLIC=false`) o endpoint `/v3/api-docs` ainda geraria metadados internamente e dependeria exclusivamente do filtro de segurança; desabilitar no Springdoc e na `SecurityFilterChain` garante dupla proteção.
  - *Adicionar `@SecurityRequirement` global no `OpenAPI` raiz*: rejeitada porque marcaria `POST /auth/login` e `POST /auth/register` como protegidos no Swagger UI; aplicar `@SecurityRequirement` apenas nas operações protegidas comunica com precisão quais endpoints exigem token Bearer.

---

## 2. Anotações OpenAPI nos Controllers Existentes (`auth`, `cliente`, `catalogo`)

- **Decision**: Adicionar anotações não invasivas do `io.swagger.v3.oas.annotations.*` (`@Tag`, `@Operation`, `@Parameter`, `@ApiResponses`/`@ApiResponse`, e `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`) diretamente nos controllers `AuthController`, `ClienteController` e `ServicoController`, além de `@Schema` descritivo quando útil nos DTOs, aplicando `@SecurityRequirement` apenas em `AuthController.getCurrentProfile()` (`GET /auth/me`), `ClienteController` (classe toda) e `ServicoController` (classe toda), deixando `POST /auth/login` e `POST /auth/register` explicitamente públicos.
- **Rationale**:
  - Torna o Swagger UI imediatamente utilizável para testes interativos (autenticar em `POST /auth/login`, colar o token no botão **Authorize** e testar todos os endpoints de `auth`, `cliente` e `catalogo`).
  - Não altera assinaturas de métodos, rotas, status HTTP, regras de validação ou payloads JSON (`camelCase`), garantindo zero quebra de contratos validados em `[S2-01]`, `[S2-02]` e `[S2-03]`.
- **Alternatives considered**:
  - *Manter apenas um arquivo YAML estático sem anotações nos controllers*: rejeitada porque o Swagger UI dinâmico gerado pelo `springdoc-openapi` não exibiria descrições ricas, exemplos de erro padronizados (`ApiErrorResponse`) nem a distinção clara entre rotas públicas e rotas protegidas por Bearer JWT.
  - *Criar interfaces Java separadas (`*Api.java`) só para anotações Swagger*: rejeitada por adicionar boilerplate desnecessário contra o princípio de pragmatismo de MVP da Constituição.

---

## 3. Revisão e Endurecimento do Tratamento Global de Exceções (`GlobalSecurityExceptionHandler`)

- **Decision**: Estender `GlobalSecurityExceptionHandler` em `com.br.lfp.jujubas.auth.exception` mantendo todos os handlers atuais (`MethodArgumentNotValidException`, `HttpMessageNotReadableException`, `InvalidCredentialsException`, `AuthenticationCredentialsNotFoundException`, `RegistrationDisabledException`, `DomainResourceNotFoundException`, `DuplicateEmailException`, `DataIntegrityViolationException`) e adicionando handlers específicos que retornam sempre `ApiErrorResponse` padronizado (sem stack traces nem entidades JPA):
  - `MethodArgumentTypeMismatchException` → `400 Bad Request` (`"Parâmetro inválido: <nome>."`)
  - `MissingServletRequestParameterException` → `400 Bad Request` (`"Parâmetro obrigatório ausente: <nome>."`)
  - `ConstraintViolationException` → `400 Bad Request` (com `fieldErrors` padronizados)
  - `AccessDeniedException` → `403 Forbidden`
  - `NoResourceFoundException` e `NoHandlerFoundException` → `404 Not Found` (`"Recurso ou rota não encontrada."`)
  - `HttpRequestMethodNotSupportedException` → `405 Method Not Allowed` (`"Método HTTP não suportado para este recurso."`)
  - `HttpMediaTypeNotSupportedException` → `415 Unsupported Media Type` (`"Tipo de mídia não suportado. Utilize application/json."`)
  Preservar `ClienteExceptionHandler` e `ServicoExceptionHandler` inalterados para manter compatibilidade integral com os testes `@WebMvcTest` existentes de `[S2-02]` e `[S2-03]`.
- **Rationale**:
  - O mapeamento atual no `GlobalSecurityExceptionHandler` não interceptava `NoResourceFoundException`, `HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException`, `MissingServletRequestParameterException`, `ConstraintViolationException` nem `MethodArgumentTypeMismatchException` globalmente — cenários comuns em baterias Postman/Swagger/automação que podem gerar respostas HTML/padrão inconsistentes ou `500` caso alguma exceção de binding/roteamento escape do fluxo esperado.
  - Evitar um handler cego para `Exception.class` impede mascaramento de falhas legítimas de infraestrutura ou interferência em endpoints internos do `springdoc-openapi` / Actuator, enquanto cobre explicitamente todas as exceções Web/MVC e de validação previsíveis nos fluxos da Semana 2.
- **Alternatives considered**:
  - *Substituir todos os handlers por um `@ExceptionHandler(Exception.class)` genérico retornando `400` ou `500` genérico*: rejeitada por esconder bugs reais e quebrar a precisão semântica exigida (`400`, `401`, `403`, `404`, `405`, `409`, `415`).
  - *Remover `ClienteExceptionHandler` e `ServicoExceptionHandler`*: rejeitada porque os testes `@WebMvcTest` existentes de `cliente` e `catalogo` importam esses handlers explicitamente; mantê-los não gera conflito pois `MethodArgumentTypeMismatchException` retorna o mesmo `ApiErrorResponse` (`400 Bad Request`).

---

## 4. Coleção Versionada de Testes (Postman Collection v2.1 + Environment Template)

- **Decision**: Versionar dois arquivos JSON em `backend/docs/postman/`:
  1. `software-da-juju-semana2.postman_collection.json` (schema Postman Collection v2.1, importável nativamente tanto no **Postman** quanto no **Insomnia**).
  2. `software-da-juju-local.postman_environment.json` (template de variáveis de ambiente contendo apenas `baseUrl = http://localhost:8080` e placeholders vazios/instrutivos para `emailA`, `senhaA`, `emailB`, `senhaB`, `token`, `tokenA`, `tokenB`, `clienteId`, `clienteIdB`, `servicoId`, `servicoIdB` — **zero** senhas reais, tokens fixos ou strings de conexão de produção).
  Estruturar a coleção em 4 pastas executáveis sequencialmente com scripts de teste (`pm.test` / captura automática de `token`, `tokenA`, `tokenB`, `clienteId`, `clienteIdB`, `servicoId`, `servicoIdB`):
  - `01 - Auth`: login válido, login inválido (`401`), cadastro controlado opcional, acesso sem token (`401`), acesso com token inválido (`401`), consulta `/auth/me` (`200`).
  - `02 - Clientes`: criar (`201`), listar (`200`), buscar por `?busca=` (`200`), detalhar (`200`), atualizar (`200`), payload inválido (`400`), ID inexistente (`404`), inativar (`204`), confirmar ocultação pós-inativação (`404`).
  - `03 - Catálogo de Serviços`: criar com variação (`201`), listar sem filtro (`200`), listar com `?categoria=` (`200`), listar com `?categoria=&busca=` (`200`), detalhar (`200`), atualizar (`200`), payload inválido (`400`), ID inexistente (`404`), inativar (`204`), confirmar ocultação pós-inativação (`404`).
  - `04 - Isolamento de Domínio (A vs B)`: autenticar Cabeleireira B, criar cliente e serviço de B (capturando `clienteIdB` e `servicoIdB`), validar que Cabeleireira A não lista, não detalha (`404`), não edita (`404`) e não remove (`404`) cliente nem serviço de B, e validar com B que seus registros permaneceram intactos (`200`).
- **Rationale**:
  - Postman Collection v2.1 é o padrão universal compatível com Postman, Insomnia e execução CLI (`newman`).
  - Guardar apenas placeholders no arquivo `.postman_environment.json` cumpre integralmente a política de zero segredos no repositório.
- **Alternatives considered**:
  - *Formato proprietário de exportação do Insomnia v4*: rejeitada porque o Postman não importa nativamente exportações Insomnia v4, enquanto o Insomnia importa Postman Collection v2.1 diretamente.
  - *Arquivos `.http` apenas*: rejeitada porque o card exige explicitamente coleção Postman v2.1 ou Insomnia com variáveis de ambiente.

---

## 5. Estratégia da Bateria Automatizada de Testes de Integração (Spring Boot `4.2.0`)

- **Decision**: Espelhar exclusivamente os pacotes modulares existentes em `backend/src/test/java/com/br/lfp/jujubas/` (`auth`, `cliente`, `catalogo`) sem adicionar H2 ou Testcontainers ao `pom.xml`, criando 4 novas classes focadas em validação integrada da Semana 2:
  1. `auth/OpenApiSecurityAndGlobalErrorHandlingTest.java`: testa `OpenApiConfig` (esquema `bearerAuth`, geração `/v3/api-docs` quando `OPENAPI_PUBLIC=true`, bloqueio/indisponibilidade quando `OPENAPI_PUBLIC=false`, preservação de `401` nas rotas de negócio em ambos os cenários) e todos os novos mapeamentos do `GlobalSecurityExceptionHandler` (`400`, `401`, `403`, `404`, `405`, `409`, `415` com `ApiErrorResponse` e zero `500`).
  2. `auth/Semana2EndToEndIntegrationTest.java`: suíte `@WebMvcTest(controllers = {AuthController.class, ClienteController.class, ServicoController.class})` integrando `SecurityConfig`, `JwtService`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `AuthService`, `ClienteService`, `ServicoService`, `ClienteExceptionHandler` e `ServicoExceptionHandler` com repositórios em memória (`ConcurrentHashMap` via `@MockitoBean`). Executa o fluxo completo ponta a ponta: login A -> `/auth/me` -> CRUD Clientes A -> CRUD Serviços A -> login B -> CRUD B -> tentativas cruzadas A↔B (`404`) -> cenários de erro (`400`, `401`, `404`, `405`, `415`) -> auditoria de ausência de `senhaHash`, `usuario`, `usuarioId`, `ativo`, `trace` e garantia de zero `500`.
  3. `cliente/ClienteContractAndErrorHandlingTest.java`: complementa os testes de `cliente` cobrindo payloads malformados (`400`), IDs inválidos (`400`), método HTTP não suportado (`405`), Content-Type não suportado (`415`), token expirado/adulterado (`401`), inativação e acesso pós-inativação (`404`), acesso cruzado (`404`), ausência de vazamento de campos internos da entidade `Cliente` e zero `500`.
  4. `catalogo/ServicoContractAndErrorHandlingTest.java`: complementa os testes de `catalogo` cobrindo payloads malformados (`400`), violações monetárias/recorrência (`400`), IDs inválidos (`400`), método HTTP não suportado (`405`), Content-Type não suportado (`415`), token expirado/adulterado (`401`), acesso pós-inativação (`404`), acesso cruzado (`404`), ausência de vazamento de campos internos da entidade `Servico` e zero `500`.
- **Rationale**:
  - A suíte atual do projeto (`.\mvnw.cmd test`) executa sem precisar de PostgreSQL ou Docker ativos, utilizando `@WebMvcTest` com Spring Security real e JWT real (`TestJwtSupport`).
  - Combinar os 3 controllers reais + serviços reais + camada de segurança real em `Semana2EndToEndIntegrationTest` valida os fluxos ponta a ponta da Semana 2 de forma determinística, rápida e reproduzível em qualquer máquina/CI, mantendo o `pom.xml` inalterado e respeitando exatamente os pacotes `auth`, `cliente` e `catalogo` em `src/test/java`.
  - A validação em runtime contra PostgreSQL real + Flyway + Swagger UI + coleção Postman/Insomnia complementa a bateria automatizada conforme documentado no `quickstart.md`.
- **Alternatives considered**:
  - *Subir `@SpringBootTest` com H2 em memória*: rejeitada por exigir adição de dependência H2 no `pom.xml` e divergir do dialeto PostgreSQL/Flyway usado pelo projeto (`V1`–`V3` com tipos PostgreSQL e `ddl-auto=validate`).
  - *Adicionar Testcontainers no `pom.xml`*: rejeitada por exigir Docker no ambiente de build e alterar dependências sem necessidade para o escopo de `[S2-04]`.
