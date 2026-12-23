# Pesquisa Técnica e Decisões de Arquitetura: CRUD Completo do Catálogo de Serviços com Isolamento de Domínio

**Feature**: `004-crud-catalogo-servicos` | **Card**: `[S2-03]` | **Data**: 2026-12-15  
**Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas da Phase 0 para implementar o módulo `catalogo` no backend do **Software da Juju**, respeitando a [constitution.md](../../.specify/memory/constitution.md), o esquema `V1__criar_tabelas_iniciais.sql` e o contrato modular de isolamento definido em [domain-isolation-contract.md](../002-autenticacao-jwt-isolamento/contracts/domain-isolation-contract.md).

---

## 1. Estratégia de Exclusão Lógica (Soft Delete) via Flyway `V3__adicionar_ativo_servico.sql`

- **Decision**: Adicionar a coluna `ativo BOOLEAN NOT NULL DEFAULT TRUE` na tabela `servico` por meio da migration versionada `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`, acompanhada do índice composto `idx_servico_usuario_ativo (usuario_id, ativo)`. Na entidade `Servico`, mapear `@Builder.Default @NotNull @Column(name = "ativo", nullable = false) private Boolean ativo = Boolean.TRUE;` com fallback em `@PrePersist` e método de domínio `inativar()` (`this.ativo = Boolean.FALSE`). O endpoint `DELETE /servicos/{id}` executará exclusivamente inativação lógica (`ativo = false`), retornando HTTP `204 No Content`.
- **Rationale**:
  - Na `V1__criar_tabelas_iniciais.sql`, a chave estrangeira `fk_item_servico` em `item_atendimento(servico_id)` referencia `servico(id)` sem `ON DELETE CASCADE`, impedindo exclusão física quando o serviço já foi utilizado em algum atendimento.
  - A Constituição do projeto exige preservação integral de atendimentos históricos, dos preços praticados gravados em `ItemAtendimento.preco_praticado`, do faturamento 60/40 e do cálculo futuro de retornos pendentes baseado em `servico.dias_recorrencia`.
  - A inativação lógica uniforme elimina erros de violação de FK (`409`/`500`), dispensa acoplamento prematuro do módulo `catalogo` com `ItemAtendimentoRepository` (`agenda`), segue exatamente a estratégia consolidada no módulo `cliente` (`V2__adicionar_ativo_cliente.sql`) e mantém o schema compatível com `spring.jpa.hibernate.ddl-auto=validate`.
  - O uso de `@Builder.Default` garante compatibilidade integral com os testes existentes em `DomainEntitiesMappingTest` que constroem `Servico.builder()...build()` sem informar `ativo`.
- **Alternatives considered**:
  - *Exclusão física com `ON DELETE CASCADE` em `item_atendimento`*: rejeitada por destruir itens de atendimentos históricos e distorcer o faturamento 60/40, violando a Constituição.
  - *Exclusão condicional (física sem atendimentos / lógica com atendimentos)*: rejeitada por criar acoplamento cruzado desnecessário de `catalogo` sobre `agenda` e gerar dois comportamentos distintos para o mesmo endpoint.
  - *Bloquear remoção quando houver atendimentos*: rejeitada por impedir que a cabeleireira retire serviços descontinuados do seu catálogo ativo.

---

## 2. Consultas Escopadas por Proprietária e Filtros Case-Insensitive no PostgreSQL

- **Decision**: Preservar integralmente os quatro métodos já existentes em `ServicoRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`), utilizados pelos testes de isolamento do card `[S2-01]`, e adicionar cinco métodos explícitos com filtro obrigatório por `usuarioId` e `ativo = true`, ordenados deterministicamente por `LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC`:
  1. `findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(@Param("usuarioId") Long usuarioId)` — listagem geral sem filtros.
  2. `findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(@Param("usuarioId") Long usuarioId, @Param("categoria") String categoria)` — filtro exato (case-insensitive) por `categoria`.
  3. `buscarAtivosPorUsuarioENomeVariacao(@Param("usuarioId") Long usuarioId, @Param("busca") String busca)` — busca parcial (`LIKE %termo%`, case-insensitive) em `nomeVariacao`.
  4. `buscarAtivosPorUsuarioCategoriaENomeVariacao(@Param("usuarioId") Long usuarioId, @Param("categoria") String categoria, @Param("busca") String busca)` — interseção (`AND`) entre filtro de `categoria` e busca parcial em `nomeVariacao`.
  5. `Optional<Servico> findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` — query derivada Spring Data para detalhamento, atualização e inativação lógica.
- **Rationale**:
  - Separar métodos JPQL dedicados para cada combinação de filtros não nulos evita a armadilha clássica do Hibernate com PostgreSQL ao passar parâmetros nulos em expressões `LOWER(:param)` (`function lower(bytea) does not exist` / falha de inferência de tipo JDBC).
  - Todas as consultas filtram explicitamente por `usuario.id` e `ativo = true`, aproveitando o índice `idx_servico_usuario_ativo` e entregando ordenação previsível agrupada por categoria e variação para exibição no catálogo e seleção rápida na Agenda.
- **Alternatives considered**:
  - *Query JPQL única com `:categoria IS NULL OR LOWER(s.categoria) = ...`*: rejeitada pelo risco conhecido de erro de tipagem `bytea` no PostgreSQL com parâmetros `null`.
  - *Spring Data `Specification` ou QueryDSL*: rejeitada por introduzir complexidade desnecessária no MVP para apenas dois filtros opcionais.
  - *SQL nativo*: rejeitada por acoplar o repositório ao dialeto específico e abrir mão da validação estática do JPQL pelo Hibernate.

---

## 3. Contrato de DTOs, Validações Monetárias e Política de Propriedades Desconhecidas

- **Decision**: Criar Java `record` DTOs dedicados em `com.br.lfp.jujubas.catalogo.dto`, seguindo a convenção `camelCase` adotada pelos módulos `auth` e `cliente`:
  - `ServicoRequest`: compartilhado por `POST /servicos` e `PUT /servicos/{id}`, contendo:
    - `@NotBlank(message = "Categoria do serviço é obrigatória.") @Size(max = 150, message = "Categoria do serviço deve ter no máximo 150 caracteres.") String categoria`
    - `@NotBlank(message = "Nome/variação do serviço é obrigatório.") @Size(max = 150, message = "Nome/variação do serviço deve ter no máximo 150 caracteres.") String nomeVariacao`
    - `@NotNull(message = "Preço padrão do serviço é obrigatório.") @PositiveOrZero(message = "Preço padrão não pode ser negativo.") @Digits(integer = 8, fraction = 2, message = "Preço padrão deve ter no máximo 8 dígitos inteiros e 2 casas decimais.") BigDecimal precoPadrao`
    - `@Positive(message = "Dias de recorrência deve ser um número inteiro positivo.") Integer diasRecorrencia` (opcional/nullable)
  - `ServicoResponse`: contendo `Long id`, `String categoria`, `String nomeVariacao`, `BigDecimal precoPadrao` e `Integer diasRecorrencia`, com método fábrica `from(Servico)`.
  - Na camada `ServicoService`, aplicar `.trim()` em `categoria` e `nomeVariacao`, normalizar `precoPadrao` com `setScale(2, RoundingMode.UNNECESSARY)` para garantir escala monetária exata de 2 casas decimais sem arredondamentos silenciosos, e persistir `diasRecorrencia` conforme enviado (`null` permite limpar valor anterior em `PUT`).
  - Manter o comportamento padrão do Jackson 3 no Spring Boot (`FAIL_ON_UNKNOWN_PROPERTIES = false`), garantindo que qualquer `usuarioId` enviado maliciosamente no corpo JSON seja ignorado silenciosamente enquanto a proprietária é atribuída exclusivamente via `AuthenticatedUserProvider.getCurrentUserReference()`.
- **Rationale**:
  - Impede exposição direta da entidade JPA `Servico`, da associação `Usuario` e do atributo interno `ativo`.
  - Reutilizar `ServicoRequest` entre criação e atualização evita duplicação de anotações de validação e mantém simetria com `ClienteRequest`/`ClienteResponse`.
  - `@Digits(integer = 8, fraction = 2)` espelha exatamente a coluna `NUMERIC(10, 2)` da tabela `servico` e garante conformidade com a regra constitucional de precisão monetária com `BigDecimal`.
- **Alternatives considered**:
  - *Records separados `CreateServicoRequest` e `UpdateServicoRequest`*: rejeitada por duplicar código e regras idênticas de Bean Validation sem diferença semântica.
  - *Propriedades JSON em `snake_case`*: rejeitada por quebrar a consistência do contrato JSON já estabelecido em `auth` e `cliente`.
  - *Arredondar automaticamente preços com mais de 2 casas decimais (`RoundingMode.HALF_UP`)*: rejeitada porque a validação `@Digits(integer = 8, fraction = 2)` rejeita entradas imprecisas explicitamente com `400 Bad Request`.

---

## 4. Filtros Opcionais na Listagem (`GET /servicos?categoria=...&busca=...`) e Ordenação

- **Decision**: Expor dois parâmetros de query opcionais no endpoint `GET /servicos`:
  - `@RequestParam(name = "categoria", required = false) String categoria`
  - `@RequestParam(name = "busca", required = false) String busca`
  No `ServicoService`, normalizar strings `null` ou `isBlank()` para ausentes, aplicar `.trim()` nos termos informados e selecionar uma das quatro consultas dedicadas do `ServicoRepository` conforme a combinação informada (sem filtro, apenas `categoria`, apenas `busca`, ou `categoria` + `busca` em interseção `AND`).
- **Rationale**:
  - Atende diretamente aos dois casos de uso do catálogo: exibição agrupada/filtrada por categoria (ex.: *Corte*, *Coloração*, *Mechas*) e busca rápida por nome/variação na tela de Agenda.
  - Evita paginação prematura no servidor para volumes típicos de catálogo de salão individual no MVP (dezenas a poucas centenas de serviços por cabeleireira).
- **Alternatives considered**:
  - *Parâmetro único `busca` cobrindo categoria e nome*: rejeitada porque impede filtrar exatamente uma categoria específica quando o usuário seleciona uma aba/grupo de categoria no catálogo e combina com digitação parcial no nome/variação.
  - *Paginação obrigatória (`Page<ServicoResponse>`)*: rejeitada para o MVP pela simplicidade de consumo na Agenda e consistência com `GET /clientes`.

---

## 5. Reutilização do Módulo `auth` e Tratamento Padronizado de Erros sem Alterar `auth/`

- **Decision**:
  - Reutilizar diretamente `AuthenticatedUserProvider` (`getCurrentUserId()`, `getCurrentUserReference()`) e `DomainOwnershipGuard` (`requireOwned(optional, "Serviço")`) injetados no `ServicoService`.
  - Confiar na cadeia já configurada em `SecurityConfig` (`anyRequest().authenticated()` → `401` via `RestAuthenticationEntryPoint`) e no `GlobalSecurityExceptionHandler` (`400` para `MethodArgumentNotValidException` e `HttpMessageNotReadableException`, `401` para `AuthenticationCredentialsNotFoundException`, `404` para `DomainResourceNotFoundException`, `409` para `DataIntegrityViolationException`), todos retornando `ApiErrorResponse`.
  - Adicionar `ServicoExceptionHandler` (`@RestControllerAdvice(assignableTypes = ServicoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) dentro de `com.br.lfp.jujubas.catalogo.exception` exclusivamente para mapear `MethodArgumentTypeMismatchException` (ex.: `GET /servicos/abc`) para HTTP `400 Bad Request` com `ApiErrorResponse` padronizado, evitando `500 Internal Server Error` sem modificar nenhum arquivo do pacote `auth`.
- **Rationale**:
  - Respeita integralmente as restrições arquiteturais do card `[S2-03]` de manter todos os novos artefatos encapsulados no módulo `catalogo`, sem duplicar leitura de JWT e sem alterar arquivos já estabilizados do módulo `auth`.
  - Garante zero vazamento de stack traces e códigos HTTP semânticos (`400`, `401`, `404`) em todos os fluxos previstos.
- **Alternatives considered**:
  - *Alterar `GlobalSecurityExceptionHandler` no pacote `auth` para incluir `MethodArgumentTypeMismatchException`*: rejeitada para manter a entrega estritamente contida no módulo `catalogo` e `db/migration`.
  - *Retornar `403 Forbidden` em tentativas de acesso a serviços de outra cabeleireira*: rejeitada porque o padrão já consolidado em `[S2-01]` (`DomainOwnershipGuard`) e `[S2-02]` (`ClienteService`) utiliza `404 Not Found` para evitar enumeração de IDs pertencentes a outras profissionais.

---

## 6. Estratégia de Testes Automatizados (Compatível com Spring Boot `4.2.0`)

- **Decision**: Manter o `pom.xml` inalterado (sem novas dependências) e estruturar três suítes de testes em `backend/src/test/java/com/br/lfp/jujubas/catalogo/`:
  1. `ServicoEntityAndMigrationTest`: valida a anotação e valor padrão de `Servico.ativo`, `@PrePersist`, `inativar()`, Bean Validation da entidade (`categoria`, `nomeVariacao`, `precoPadrao`, `diasRecorrencia`) e presença/estrutura básica da `V3__adicionar_ativo_servico.sql`.
  2. `ServicoServiceTest`: testes unitários (JUnit 5 + Mockito) cobrindo criação (com e sem `diasRecorrencia`, trim/escala monetária `BigDecimal`, atribuição exclusiva à cabeleireira autenticada), listagem ordenada nas quatro combinações de filtro (`null`/branco, `categoria`, `busca`, e ambos combinados), detalhamento, atualização (incluindo reajuste de `precoPadrao` e limpeza de `diasRecorrencia`), inativação lógica (`ativo = false`) e `DomainResourceNotFoundException` para serviço ausente, inativo ou de outra profissional.
  3. `ServicoControllerSecurityAndIsolationTest`: testes `@WebMvcTest(controllers = ServicoController.class)` importando `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ServicoService` e `ServicoExceptionHandler`, utilizando tokens JWT reais (`TestJwtSupport`) para **Cabeleireira A** e **Cabeleireira B**. Valida: `401` sem token/token inválido/expirado, `201 Created` (ignorando `usuarioId` externo no JSON), `400 Bad Request` para campos inválidos/preço negativo ou com >2 casas decimais/recorrência `<= 0`/JSON malformado/ID inválido no path, `GET /servicos` com `?categoria=`, `?busca=` e ambos combinados, `GET/PUT/DELETE /servicos/{id}`, ocultação pós-inativação (`404`) e isolamento estrito multi-cabeleireira (`404` anti-enumeração sem alterar registros da outra profissional).
- **Rationale**:
  - Alinha-se exatamente ao padrão validado nos cards `[S2-01]` e `[S2-02]`, executando rapidamente via `.\mvnw.cmd test` sem exigir PostgreSQL ou Docker ativos durante a suíte unitária/WebMvc, enquanto a validação real contra PostgreSQL + Flyway + `ddl-auto=validate` é verificada no `quickstart.md`.
- **Alternatives considered**:
  - *Introduzir Testcontainers ou banco em memória H2*: rejeitada por adicionar dependências não previstas no `pom.xml` e, no caso de H2, divergir de comportamentos específicos de PostgreSQL como `BOOLEAN` e migrations Flyway nativas.
