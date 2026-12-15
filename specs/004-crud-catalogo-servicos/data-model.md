# Modelo de Dados e Contratos Internos: Módulo `catalogo`

**Feature**: `004-crud-catalogo-servicos` | **Card**: `[S2-03]` | **Data**: 2026-12-15  
**Spec**: [spec.md](./spec.md) | **Pesquisa**: [research.md](./research.md)

---

## 1. Evolução do Esquema PostgreSQL (Flyway)

As migrations anteriores (`V1__criar_tabelas_iniciais.sql` e `V2__adicionar_ativo_cliente.sql`) permanecem integralmente preservadas. Para suportar exclusão lógica (soft delete) mantendo íntegras todas as referências históricas em `item_atendimento.servico_id`, adiciona-se a migration versionada `backend/src/main/resources/db/migration/V3__adicionar_ativo_servico.sql`:

| Objeto | Definição SQL | Objetivo |
|---|---|---|
| Coluna `servico.ativo` | `ALTER TABLE servico ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;` | Marca serviços ativos (`TRUE`) e inativados logicamente (`FALSE`) sem quebrar `fk_item_servico` |
| Índice `idx_servico_usuario_ativo` | `CREATE INDEX idx_servico_usuario_ativo ON servico (usuario_id, ativo);` | Otimiza listagens e filtros escopados por `usuario_id` e `ativo = TRUE` |

- **Compatibilidade com Hibernate**: `spring.jpa.hibernate.ddl-auto=validate` valida exatamente `BOOLEAN NOT NULL` mapeado em `Servico.ativo`.

---

## 2. Entidade JPA `Servico` (`com.br.lfp.jujubas.catalogo.entity.Servico`)

| Atributo Java | Coluna SQL | Tipo | Restrições / Anotações | Observações |
|---|---|---|---|---|
| `id` | `id` | `Long` (`BIGINT IDENTITY`) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` | Identificador único gerado pelo banco |
| `usuario` | `usuario_id` | `Usuario` (`BIGINT`) | `@NotNull`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` | Proprietária obrigatória; nunca alterada em atualizações |
| `categoria` | `categoria` | `String` (`VARCHAR(150)`) | `@NotBlank`, `@Size(max = 150)`, `@Column(name = "categoria", nullable = false, length = 150)` | Categoria estruturada do serviço (ex.: *Corte*, *Coloração*, *Mechas*) |
| `nomeVariacao` | `nome_variacao` | `String` (`VARCHAR(150)`) | `@NotBlank`, `@Size(max = 150)`, `@Column(name = "nome_variacao", nullable = false, length = 150)` | Nome/variação do serviço (ex.: *Simples*, *Retoque de Raiz*) |
| `precoPadrao` | `preco_padrao` | `BigDecimal` (`NUMERIC(10, 2)`) | `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)`, `@Column(name = "preco_padrao", nullable = false, precision = 10, scale = 2)` | Valor monetário exato usado como referência para novos atendimentos |
| `diasRecorrencia` | `dias_recorrencia` | `Integer` (`INTEGER`) | `@Positive`, `@Column(name = "dias_recorrencia")` | Opcional; prazo em dias para retorno (ex.: `120`, `180`) |
| `ativo` | `ativo` | `Boolean` (`BOOLEAN`) | `@Builder.Default`, `@NotNull`, `@Column(name = "ativo", nullable = false)` | Padrão `Boolean.TRUE`; fallback em `@PrePersist` |

### Métodos de Domínio e Ciclo de Vida em `Servico`
- `@PrePersist`: garante `if (ativo == null) { ativo = Boolean.TRUE; }`.
- `public void inativar()`: define `this.ativo = Boolean.FALSE;` para encapsular a transição de exclusão lógica.
- **Relacionamento de Integridade com `ItemAtendimento` (`agenda`)**: `ItemAtendimento.servico` referencia `servico(id)` sem remoção em cascata e copia `precoPadrao` para `ItemAtendimento.precoPraticado` no momento do atendimento. Reajustar `precoPadrao` ou inativar `Servico` preserva integralmente os atendimentos passados, preços praticados, cálculos financeiros 60/40 e histórico de retornos.

---

## 3. Ciclo de Vida e Transições de Estado

```text
  [Inexistente]
        │
        │  POST /servicos (cabeleireira autenticada)
        ▼
  [Ativo (ativo = true)] ◄── PUT /servicos/{id} (mesma cabeleireira)
        │
        │  DELETE /servicos/{id} (mesma cabeleireira)
        ▼
  [Inativo (ativo = false)] ──► GET / PUT / DELETE /servicos/{id} retornam 404 Not Found
```

| Estado | Visível em `GET /servicos` (`?categoria=` / `?busca=`) | Acessível em `GET/PUT/DELETE /servicos/{id}` | Histórico de `ItemAtendimento` |
|---|---|---|---|
| `ativo = true` | Sim (apenas para a `Usuario` proprietária) | Sim (apenas para a `Usuario` proprietária) | Preservado |
| `ativo = false` | Não | Não (`404 Not Found` anti-enumeração) | Preservado integralmente |

---

## 4. DTOs do Módulo `catalogo` (`com.br.lfp.jujubas.catalogo.dto`)

### 4.1 `ServicoRequest` (Entrada de Criação e Atualização)

| Campo | Tipo | Validações Bean Validation | Normalização no `ServicoService` |
|---|---|---|---|
| `categoria` | `String` | `@NotBlank(message = "Categoria do serviço é obrigatória.")`, `@Size(max = 150, message = "Categoria do serviço deve ter no máximo 150 caracteres.")` | `.trim()` aplicado antes de persistir |
| `nomeVariacao` | `String` | `@NotBlank(message = "Nome/variação do serviço é obrigatório.")`, `@Size(max = 150, message = "Nome/variação do serviço deve ter no máximo 150 caracteres.")` | `.trim()` aplicado antes de persistir |
| `precoPadrao` | `BigDecimal` | `@NotNull(message = "Preço padrão do serviço é obrigatório.")`, `@PositiveOrZero(message = "Preço padrão não pode ser negativo.")`, `@Digits(integer = 8, fraction = 2, message = "Preço padrão deve ter no máximo 8 dígitos inteiros e 2 casas decimais.")` | `setScale(2, RoundingMode.UNNECESSARY)` aplicado antes de persistir |
| `diasRecorrencia` | `Integer` | `@Positive(message = "Dias de recorrência deve ser um número inteiro positivo.")` | Opcional (`null` permitido; limpa valor anterior em `PUT`) |

- **Propriedades Desconhecidas (ex.: `usuarioId`)**: ignoradas pelo Jackson (comportamento padrão); a proprietária é resolvida exclusivamente via `AuthenticatedUserProvider.getCurrentUserReference()`.

### 4.2 `ServicoResponse` (Saída de Criação, Listagem, Detalhe e Atualização)

| Campo | Tipo | Origem | Observações |
|---|---|---|---|
| `id` | `Long` | `servico.getId()` | Identificador único do serviço |
| `categoria` | `String` | `servico.getCategoria()` | Categoria do serviço |
| `nomeVariacao` | `String` | `servico.getNomeVariacao()` | Nome/variação do serviço |
| `precoPadrao` | `BigDecimal` | `servico.getPrecoPadrao()` | Preço padrão com 2 casas decimais |
| `diasRecorrencia` | `Integer` | `servico.getDiasRecorrencia()` | Prazo sugerido em dias (pode ser `null`) |

- **Fábrica estática**: `public static ServicoResponse from(Servico servico)`.
- **Campos omitidos intencionalmente**: `usuario` / `usuarioId` e `ativo` nunca são expostos na resposta.

### 4.3 `ApiErrorResponse` (Reutilizado de `com.br.lfp.jujubas.auth.dto`)

Todas as falhas previstas retornam `ApiErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`) sem stack traces:
- `400 Bad Request`: falha de Bean Validation (`MethodArgumentNotValidException`), JSON inválido ou tipo numérico incompatível (`HttpMessageNotReadableException`), ou ID inválido no path (`MethodArgumentTypeMismatchException` via `ServicoExceptionHandler`).
- `401 Unauthorized`: token ausente, inválido, expirado ou conta removida (`RestAuthenticationEntryPoint` / `AuthenticationCredentialsNotFoundException`).
- `404 Not Found`: serviço inexistente, inativo ou pertencente a outra cabeleireira (`DomainResourceNotFoundException` via `GlobalSecurityExceptionHandler`).

---

## 5. Contrato do `ServicoRepository` (`com.br.lfp.jujubas.catalogo.repository.ServicoRepository`)

### Métodos Existentes Preservados (`[S2-01]`)
- `List<Servico> findAllByUsuarioId(Long usuarioId)`
- `Optional<Servico> findByIdAndUsuarioId(Long id, Long usuarioId)`
- `boolean existsByIdAndUsuarioId(Long id, Long usuarioId)`
- `void deleteByIdAndUsuarioId(Long id, Long usuarioId)`

### Novos Métodos Escopados por Proprietária e Estado Ativo (`[S2-03]`)

| Método | Consulta JPQL / Derivada | Uso |
|---|---|---|
| `findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(Long usuarioId)` | `@Query("SELECT s FROM Servico s WHERE s.usuario.id = :usuarioId AND s.ativo = true ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC")` | Listagem geral `GET /servicos` sem filtros |
| `findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(Long usuarioId, String categoria)` | `@Query("SELECT s FROM Servico s WHERE s.usuario.id = :usuarioId AND s.ativo = true AND LOWER(s.categoria) = LOWER(:categoria) ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC")` | Filtro por categoria `GET /servicos?categoria=...` |
| `buscarAtivosPorUsuarioENomeVariacao(Long usuarioId, String busca)` | `@Query("SELECT s FROM Servico s WHERE s.usuario.id = :usuarioId AND s.ativo = true AND LOWER(s.nomeVariacao) LIKE LOWER(CONCAT('%', :busca, '%')) ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC")` | Busca por variação `GET /servicos?busca=...` |
| `buscarAtivosPorUsuarioCategoriaENomeVariacao(Long usuarioId, String categoria, String busca)` | `@Query("SELECT s FROM Servico s WHERE s.usuario.id = :usuarioId AND s.ativo = true AND LOWER(s.categoria) = LOWER(:categoria) AND LOWER(s.nomeVariacao) LIKE LOWER(CONCAT('%', :busca, '%')) ORDER BY LOWER(s.categoria) ASC, LOWER(s.nomeVariacao) ASC, s.id ASC")` | Filtro combinado `GET /servicos?categoria=...&busca=...` |
| `findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` | Query derivada Spring Data (`WHERE id = ? AND usuario_id = ? AND ativo = true`) | Detalhar, atualizar e inativar serviço |

---

## 6. Orquestração no `ServicoService` (`com.br.lfp.jujubas.catalogo.service.ServicoService`)

| Operação | Transação | Fluxo de Segurança e Domínio |
|---|---|---|
| `criar(ServicoRequest)` | `@Transactional` | Obtém `Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference()`, normaliza `categoria`, `nomeVariacao` e `precoPadrao`, constrói `Servico` com `ativo = true`, persiste via `save(...)` e retorna `ServicoResponse.from(...)`. |
| `listar(String categoria, String busca)` | `@Transactional(readOnly = true)` | Obtém `Long usuarioId = authenticatedUserProvider.getCurrentUserId()`; normaliza `categoria` e `busca` (`null`/branco → ausente; caso contrário `.trim()`); despacha para o método correspondente do `ServicoRepository` e mapeia para `List<ServicoResponse>`. |
| `buscarPorId(Long id)` | `@Transactional(readOnly = true)` | Obtém `usuarioId = authenticatedUserProvider.getCurrentUserId()`; resolve `DomainOwnershipGuard.requireOwned(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId), "Serviço")` (`404` se ausente, inativo ou de outra profissional). |
| `atualizar(Long id, ServicoRequest)` | `@Transactional` | Busca via `buscarServicoAtivoDaUsuaria(id)`, atualiza `categoria`, `nomeVariacao`, `precoPadrao` e `diasRecorrencia` (sem alterar `usuario` nem `ativo`) e retorna `ServicoResponse.from(...)`. |
| `inativar(Long id)` | `@Transactional` | Busca via `buscarServicoAtivoDaUsuaria(id)` e chama `servico.inativar()`, persistindo `ativo = false`. |
