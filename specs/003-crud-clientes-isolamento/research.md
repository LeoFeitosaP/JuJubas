# Pesquisa Técnica e Decisões de Arquitetura: CRUD Completo de Clientes com Isolamento de Domínio

**Feature**: `003-crud-clientes-isolamento` | **Card**: `[S2-02]` | **Data**: 2026-12-14  
**Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas da Phase 0 para implementar o módulo `cliente` no backend do **Software da Juju**, respeitando a [constitution.md](../../.specify/memory/constitution.md), o esquema `V1__criar_tabelas_iniciais.sql` e o contrato modular de isolamento definido em [domain-isolation-contract.md](../002-autenticacao-jwt-isolamento/contracts/domain-isolation-contract.md).

---

## 1. Estratégia de Exclusão Lógica (Soft Delete) via Flyway `V2__adicionar_ativo_cliente.sql`

- **Decision**: Adicionar a coluna `ativo BOOLEAN NOT NULL DEFAULT TRUE` na tabela `cliente` por meio da migration versionada `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`, acompanhada do índice composto `idx_cliente_usuario_ativo (usuario_id, ativo)`. Na entidade `Cliente`, mapear `@Builder.Default @NotNull @Column(name = "ativo", nullable = false) private Boolean ativo = Boolean.TRUE;` com fallback em `@PrePersist` e método de domínio `inativar()` (`this.ativo = Boolean.FALSE`). O endpoint `DELETE /clientes/{id}` executará exclusivamente inativação lógica (`ativo = false`), retornando HTTP `204 No Content`.
- **Rationale**:
  - Na `V1__criar_tabelas_iniciais.sql`, a chave estrangeira `fk_atendimento_cliente` em `atendimento(cliente_id)` referencia `cliente(id)` sem `ON DELETE CASCADE`, impedindo exclusão física quando existem atendimentos vinculados.
  - A Constituição do projeto exige preservação integral de atendimentos históricos, fichas técnicas (`anotacoes_tecnicas`) e faturamento 60/40 para atendimentos `CONCLUIDO`.
  - A inativação lógica uniforme elimina erros de violação de FK (`409`/`500`), dispensa acoplamento prematuro do módulo `cliente` com `AtendimentoRepository` (`agenda`), e mantém o estado consistente em `spring.jpa.hibernate.ddl-auto=validate`.
  - O uso de `@Builder.Default` garante compatibilidade integral com os testes existentes em `DomainEntitiesMappingTest` que constroem `Cliente.builder()...build()` sem informar `ativo`.
- **Alternatives considered**:
  - *Exclusão física com `ON DELETE CASCADE` em `atendimento`*: rejeitada por destruir histórico financeiro e fichas técnicas, violando a Constituição.
  - *Exclusão condicional (física sem atendimentos / lógica com atendimentos)*: rejeitada por criar dependência cruzada desnecessária de `cliente` sobre `agenda` e gerar dois comportamentos distintos para o mesmo endpoint.
  - *Bloquear remoção quando houver atendimentos*: rejeitada por prejudicar a usabilidade da cabeleireira que deseja limpar clientes antigas da carteira ativa.

---

## 2. Consultas Escopadas por Proprietária e Busca Case-Insensitive no PostgreSQL

- **Decision**: Preservar integralmente os métodos já existentes em `ClienteRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`), utilizados pelos testes de isolamento do card `[S2-01]`, e adicionar três métodos explícitos com filtro obrigatório por `usuarioId` e `ativo = true`:
  1. `findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(Long usuarioId)` — JPQL: `SELECT c FROM Cliente c WHERE c.usuario.id = :usuarioId AND c.ativo = true ORDER BY LOWER(c.nome) ASC, c.id ASC`.
  2. `buscarAtivasPorUsuarioETermo(Long usuarioId, String termo)` — JPQL: `SELECT c FROM Cliente c WHERE c.usuario.id = :usuarioId AND c.ativo = true AND (LOWER(c.nome) LIKE LOWER(CONCAT('%', :termo, '%')) OR LOWER(c.telefone) LIKE LOWER(CONCAT('%', :termo, '%'))) ORDER BY LOWER(c.nome) ASC, c.id ASC`.
  3. `findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` — Spring Data derived query para detalhamento, atualização e inativação.
- **Rationale**:
  - Separar a listagem sem filtro da busca com `:termo` evita a armadilha clássica do Hibernate com PostgreSQL ao passar parâmetros nulos em expressões `LOWER(:termo)` (`function lower(bytea) does not exist` / falha de inferência de tipo JDBC).
  - Todas as consultas filtram explicitamente por `usuario.id` e `ativo = true`, aproveitando o índice `idx_cliente_usuario_ativo` e garantindo ordenação determinística (`LOWER(c.nome) ASC, c.id ASC`) para seleção rápida na tela de Agenda.
- **Alternatives considered**:
  - *Query JPQL única com `:termo IS NULL OR LOWER(c.nome) LIKE ...`*: rejeitada pelo risco conhecido de erro de tipagem `bytea` no PostgreSQL com `termo == null`.
  - *Spring Data `Specification` ou QueryDSL*: rejeitada por introduzir complexidade desnecessária no MVP para apenas dois campos de busca.
  - *SQL nativo*: rejeitada por acoplar desnecessariamente o repositório ao dialeto específico e perder validação estática do JPQL.

---

## 3. Contrato de DTOs, Validações e Política de Propriedades Desconhecidas

- **Decision**: Criar Java `record` DTOs dedicados em `com.br.lfp.jujubas.cliente.dto`, seguindo a convenção `camelCase` adotada pelo módulo `auth`:
  - `ClienteRequest`: compartilhado por `POST /clientes` e `PUT /clientes/{id}`, contendo `@NotBlank @Size(max = 150) String nome`, `@NotBlank @Size(max = 20) String telefone`, `@PastOrPresent LocalDate dataNascimento` (opcional) e `String observacoesGerais` (opcional).
  - `ClienteResponse`: contendo `Long id`, `String nome`, `String telefone`, `LocalDate dataNascimento` e `String observacoesGerais`, com método fábrica `from(Cliente)`.
  - Na camada `ClienteService`, aplicar `.trim()` em `nome` e `telefone`, e normalizar `observacoesGerais` em branco para `null` antes de persistir.
  - Manter o comportamento padrão do Jackson 3 no Spring Boot (`FAIL_ON_UNKNOWN_PROPERTIES = false`), garantindo que qualquer `usuarioId` enviado maliciosamente no corpo JSON seja ignorado silenciosamente enquanto a proprietária é atribuída exclusivamente via `AuthenticatedUserProvider.getCurrentUserReference()`.
- **Rationale**:
  - Impede exposição direta da entidade JPA `Cliente`, da associação `Usuario` e do atributo interno `ativo`.
  - Reutilizar `ClienteRequest` entre criação e atualização evita duplicação de anotações de validação e contratos idênticos, mantendo o padrão conciso de records do pacote `auth.dto`.
  - O padrão `camelCase` (`dataNascimento`, `observacoesGerais`) mantém consistência com `UsuarioProfileResponse` (`criadoEm`) e `AuthResponse` (`accessToken`, `expiresInSeconds`).
- **Alternatives considered**:
  - *Records separados `CreateClienteRequest` e `UpdateClienteRequest` com os mesmos campos*: rejeitada por duplicar código e regras de Bean Validation sem diferença semântica.
  - *Propriedades JSON em `snake_case`*: rejeitada por quebrar a consistência do contrato JSON já estabelecido no módulo `auth`.
  - *Atualização parcial via `PATCH`*: rejeitada porque o card `[S2-02]` especifica `PUT /clientes/{id}` com `nome` e `telefone` obrigatórios.

---

## 4. Parâmetro Único de Busca (`GET /clientes?busca=...`)

- **Decision**: Expor o parâmetro de query opcional `@RequestParam(name = "busca", required = false) String busca` no endpoint `GET /clientes`. Quando `busca == null` ou `busca.isBlank()`, o `ClienteService` executa a listagem completa de clientes ativas da cabeleireira ordenada alfabeticamente; caso contrário, executa `buscarAtivasPorUsuarioETermo(usuarioId, busca.trim())` aplicando correspondência parcial case-insensitive em `nome` ou `telefone`.
- **Rationale**:
  - Atende diretamente à experiência de seleção rápida na tela de Agenda com um único campo de pesquisa onde a cabeleireira pode digitar parte do nome ou dos dígitos do telefone.
  - Evita paginação prematura no servidor para volumes típicos de salão individual no MVP (dezenas a centenas de clientes por cabeleireira).
- **Alternatives considered**:
  - *Dois parâmetros separados (`nome` e `telefone`)*: rejeitada por exigir que o frontend ou a usuária escolha previamente o tipo de dado digitado na busca rápida.
  - *Paginação obrigatória (`Page<ClienteResponse>`)*: rejeitada para o MVP pela simplicidade de consumo na Agenda e por manter a resposta direta como array JSON ordenado.

---

## 5. Reutilização do Módulo `auth` e Tratamento Padronizado de Erros sem Alterar `auth/`

- **Decision**:
  - Reutilizar diretamente `AuthenticatedUserProvider` (`getCurrentUserId()`, `getCurrentUserReference()`) e `DomainOwnershipGuard` (`requireOwned(optional, "Cliente")`) injetados no `ClienteService`.
  - Confiar na cadeia já configurada em `SecurityConfig` (`anyRequest().authenticated()` → `401` via `RestAuthenticationEntryPoint`) e no `GlobalSecurityExceptionHandler` (`400` para `MethodArgumentNotValidException` e `HttpMessageNotReadableException`, `401` para `AuthenticationCredentialsNotFoundException`, `404` para `DomainResourceNotFoundException`, `409` para `DataIntegrityViolationException`), todos retornando `ApiErrorResponse`.
  - Adicionar `ClienteExceptionHandler` (`@RestControllerAdvice(assignableTypes = ClienteController.class)`) dentro de `com.br.lfp.jujubas.cliente.exception` exclusivamente para mapear `MethodArgumentTypeMismatchException` (ex.: `GET /clientes/abc`) para HTTP `400 Bad Request` com `ApiErrorResponse` padronizado, evitando `500 Internal Server Error` sem modificar nenhum arquivo do pacote `auth`.
- **Rationale**:
  - Respeita integralmente as restrições arquiteturais do card `[S2-02]` de manter todos os novos artefatos encapsulados no módulo `cliente`, sem duplicar leitura de JWT e sem alterar arquivos já estabilizados do módulo `auth`.
  - Garante zero vazamento de stack traces e códigos HTTP semânticos (`400`, `401`, `404`) em todos os fluxos previstos.
- **Alternatives considered**:
  - *Alterar `GlobalSecurityExceptionHandler` no pacote `auth` para incluir `MethodArgumentTypeMismatchException`*: rejeitada para manter a entrega estritamente contida no módulo `cliente` e `db/migration`.
  - *Não tratar `MethodArgumentTypeMismatchException`*: rejeitada porque o tratamento padrão do Spring MVC sem handler explícito quebraria o formato padronizado `ApiErrorResponse`.

---

## 6. Estratégia de Testes Automatizados (Compatível com Spring Boot `4.2.0`)

- **Decision**: Manter o `pom.xml` inalterado (sem novas dependências) e estruturar três suítes de testes em `backend/src/test/java/com/br/lfp/jujubas/cliente/`:
  1. `ClienteEntityAndMigrationTest`: valida a anotação e valor padrão de `Cliente.ativo`, `@PrePersist`, `inativar()`, Bean Validation da entidade e presença/estrutura básica da `V2__adicionar_ativo_cliente.sql`.
  2. `ClienteServiceTest`: testes unitários (JUnit 5 + Mockito) cobrindo criação (com e sem opcionais, trim/normalização, atribuição exclusiva à cabeleireira autenticada), listagem ordenada, busca por termo (`null`/branco vs nome/telefone), detalhamento, atualização, inativação lógica (`ativo = false`) e `DomainResourceNotFoundException` para cliente ausente, inativa ou de outra profissional.
  3. `ClienteControllerSecurityAndIsolationTest`: testes `@WebMvcTest(controllers = ClienteController.class)` importando `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ClienteService` e `ClienteExceptionHandler`, utilizando tokens JWT reais (`TestJwtSupport`) para **Cabeleireira A** e **Cabeleireira B**. Valida: `401` sem token/token inválido/expirado, `201 Created` (com ignorância de `usuarioId` externo no JSON), `400 Bad Request` para campos inválidos/JSON malformado/ID inválido no path, `GET /clientes` e `GET /clientes?busca=...`, `GET/PUT/DELETE /clientes/{id}`, ocultação pós-inativação (`404`) e isolamento estrito multi-cabeleireira (`404` anti-enumeração sem alterar registros da outra profissional).
- **Rationale**:
  - Alinha-se ao padrão validado no card `[S2-01]` (`AuthServiceTest`, `SecurityFilterChainAndCorsTest`, `MultiTenantDomainIsolationTest`), executando rapidamente via `.\mvnw.cmd test` sem exigir PostgreSQL ou Docker ativos durante a suíte unitária/WebMvc, enquanto a validação real contra PostgreSQL + Flyway + `ddl-auto=validate` é verificada no `quickstart.md`.
- **Alternatives considered**:
  - *Introduzir Testcontainers ou banco em memória H2*: rejeitada por adicionar dependências não previstas no `pom.xml` e, no caso de H2, divergir de comportamentos específicos de PostgreSQL como `BOOLEAN` e migrations Flyway nativas.
