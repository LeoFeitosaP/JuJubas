# Modelo de Dados e Contratos Internos: Módulo `cliente`

**Feature**: `003-crud-clientes-isolamento` | **Card**: `[S2-02]` | **Data**: 2026-12-14  
**Spec**: [spec.md](./spec.md) | **Pesquisa**: [research.md](./research.md)

---

## 1. Evolução do Esquema PostgreSQL (Flyway)

A migration `V1__criar_tabelas_iniciais.sql` permanece integralmente preservada. Para suportar exclusão lógica (soft delete) mantendo íntegras todas as referências históricas em `atendimento.cliente_id`, adiciona-se a migration versionada `backend/src/main/resources/db/migration/V2__adicionar_ativo_cliente.sql`:

| Objeto | Definição SQL | Objetivo |
|---|---|---|
| Coluna `cliente.ativo` | `ALTER TABLE cliente ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;` | Marca registros ativos (`TRUE`) e inativados logicamente (`FALSE`) sem quebrar `fk_atendimento_cliente` |
| Índice `idx_cliente_usuario_ativo` | `CREATE INDEX idx_cliente_usuario_ativo ON cliente (usuario_id, ativo);` | Otimiza listagens e buscas filtradas por `usuario_id` e `ativo = TRUE` |

- **Compatibilidade com Hibernate**: `spring.jpa.hibernate.ddl-auto=validate` valida exatamente `BOOLEAN NOT NULL` mapeado em `Cliente.ativo`.

---

## 2. Entidade JPA `Cliente` (`com.br.lfp.jujubas.cliente.entity.Cliente`)

| Atributo Java | Coluna SQL | Tipo | Restrições / Anotações | Observações |
|---|---|---|---|---|
| `id` | `id` | `Long` (`BIGINT IDENTITY`) | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` | Identificador único gerado pelo banco |
| `usuario` | `usuario_id` | `Usuario` (`BIGINT`) | `@NotNull`, `@ManyToOne(fetch = FetchType.LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` | Proprietária obrigatória; nunca alterada em atualizações |
| `nome` | `nome` | `String` (`VARCHAR(150)`) | `@NotBlank`, `@Size(max = 150)`, `@Column(nullable = false, length = 150)` | Nome da cliente |
| `telefone` | `telefone` | `String` (`VARCHAR(20)`) | `@NotBlank`, `@Size(max = 20)`, `@Column(nullable = false, length = 20)` | Telefone para contato e futura higienização `wa.me` |
| `dataNascimento` | `data_nascimento` | `LocalDate` (`DATE`) | `@Column(name = "data_nascimento")` | Opcional; data de calendário sem horário |
| `observacoesGerais` | `observacoes_gerais` | `String` (`TEXT`) | `@Column(name = "observacoes_gerais", columnDefinition = "TEXT")` | Opcional; texto livre sem `@Lob` |
| `ativo` | `ativo` | `Boolean` (`BOOLEAN`) | `@Builder.Default`, `@NotNull`, `@Column(name = "ativo", nullable = false)` | Padrão `Boolean.TRUE`; fallback em `@PrePersist` |

### Métodos de Domínio e Ciclo de Vida em `Cliente`
- `@PrePersist`: garante `if (ativo == null) { ativo = Boolean.TRUE; }`.
- `public void inativar()`: define `this.ativo = Boolean.FALSE;` para encapsular a transição de exclusão lógica.
- **Relacionamento de Integridade com `Atendimento` (`agenda`)**: `Atendimento.cliente` referencia `cliente(id)` sem remoção em cascata; ao inativar `Cliente`, todos os registros de `Atendimento`, `ItemAtendimento` e cálculos financeiros permanecem intactos.

---

## 3. Ciclo de Vida e Transições de Estado

```text
  [Inexistente]
        │
        │  POST /clientes (cabeleireira autenticada)
        ▼
  [Ativa (ativo = true)] ◄── PUT /clientes/{id} (mesma cabeleireira)
        │
        │  DELETE /clientes/{id} (mesma cabeleireira)
        ▼
  [Inativa (ativo = false)] ──► GET / PUT / DELETE /clientes/{id} retornam 404 Not Found
```

| Estado | Visível em `GET /clientes` e `?busca=` | Acessível em `GET/PUT/DELETE /clientes/{id}` | Histórico de `Atendimento` |
|---|---|---|---|
| `ativo = true` | Sim (apenas para a `Usuario` proprietária) | Sim (apenas para a `Usuario` proprietária) | Preservado |
| `ativo = false` | Não | Não (`404 Not Found` anti-enumeração) | Preservado integralmente |

---

## 4. DTOs do Módulo `cliente` (`com.br.lfp.jujubas.cliente.dto`)

### 4.1 `ClienteRequest` (Entrada de Criação e Atualização)

| Campo | Tipo | Validações Bean Validation | Normalização no `ClienteService` |
|---|---|---|---|
| `nome` | `String` | `@NotBlank(message = "Nome da cliente é obrigatório.")`, `@Size(max = 150, message = "Nome da cliente deve ter no máximo 150 caracteres.")` | `.trim()` aplicado antes de persistir |
| `telefone` | `String` | `@NotBlank(message = "Telefone da cliente é obrigatório.")`, `@Size(max = 20, message = "Telefone da cliente deve ter no máximo 20 caracteres.")` | `.trim()` aplicado antes de persistir |
| `dataNascimento` | `LocalDate` | `@PastOrPresent(message = "Data de nascimento não pode ser futura.")` | Opcional (`null` permitido; limpa valor anterior em `PUT`) |
| `observacoesGerais` | `String` | Opcional (sem limite rígido de tamanho no MVP) | Se `observacoesGerais == null` ou `.isBlank()`, normaliza para `null`; caso contrário `.trim()` |

- **Propriedades Desconhecidas (ex.: `usuarioId`)**: ignoradas pelo Jackson (comportamento padrão); a proprietária é resolvida exclusivamente via `AuthenticatedUserProvider.getCurrentUserReference()`.

### 4.2 `ClienteResponse` (Saída de Criação, Listagem, Detalhe e Atualização)

| Campo | Tipo | Origem | Observações |
|---|---|---|---|
| `id` | `Long` | `cliente.getId()` | Identificador único da cliente |
| `nome` | `String` | `cliente.getNome()` | Nome cadastrado |
| `telefone` | `String` | `cliente.getTelefone()` | Telefone cadastrado |
| `dataNascimento` | `LocalDate` | `cliente.getDataNascimento()` | Pode ser `null` |
| `observacoesGerais` | `String` | `cliente.getObservacoesGerais()` | Pode ser `null` |

- **Fábrica estática**: `public static ClienteResponse from(Cliente cliente)`.
- **Campos omitidos intencionalmente**: `usuario` / `usuarioId` e `ativo` nunca são expostos na resposta.

### 4.3 `ApiErrorResponse` (Reutilizado de `com.br.lfp.jujubas.auth.dto`)

Todas as falhas previstas retornam `ApiErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`) sem stack traces:
- `400 Bad Request`: falha de Bean Validation (`MethodArgumentNotValidException`), JSON inválido (`HttpMessageNotReadableException`) ou ID inválido no path (`MethodArgumentTypeMismatchException` via `ClienteExceptionHandler`).
- `401 Unauthorized`: token ausente, inválido, expirado ou conta removida (`RestAuthenticationEntryPoint` / `AuthenticationCredentialsNotFoundException`).
- `404 Not Found`: cliente inexistente, inativa ou pertencente a outra cabeleireira (`DomainResourceNotFoundException` via `GlobalSecurityExceptionHandler`).

---

## 5. Contrato do `ClienteRepository` (`com.br.lfp.jujubas.cliente.repository.ClienteRepository`)

### Métodos Existentes Preservados (`[S2-01]`)
- `List<Cliente> findAllByUsuarioId(Long usuarioId)`
- `Optional<Cliente> findByIdAndUsuarioId(Long id, Long usuarioId)`
- `boolean existsByIdAndUsuarioId(Long id, Long usuarioId)`
- `void deleteByIdAndUsuarioId(Long id, Long usuarioId)`

### Novos Métodos Escopados por Proprietária e Estado Ativo (`[S2-02]`)

| Método | Consulta JPQL / Derivada | Uso |
|---|---|---|
| `findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(Long usuarioId)` | `@Query("SELECT c FROM Cliente c WHERE c.usuario.id = :usuarioId AND c.ativo = true ORDER BY LOWER(c.nome) ASC, c.id ASC")` | Listagem padrão `GET /clientes` sem termo de busca |
| `buscarAtivasPorUsuarioETermo(Long usuarioId, String termo)` | `@Query("SELECT c FROM Cliente c WHERE c.usuario.id = :usuarioId AND c.ativo = true AND (LOWER(c.nome) LIKE LOWER(CONCAT('%', :termo, '%')) OR LOWER(c.telefone) LIKE LOWER(CONCAT('%', :termo, '%'))) ORDER BY LOWER(c.nome) ASC, c.id ASC")` | Busca rápida `GET /clientes?busca=...` |
| `findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` | Query derivada Spring Data (`WHERE id = ? AND usuario_id = ? AND ativo = true`) | Detalhar, atualizar e inativar cliente |

---

## 6. Orquestração no `ClienteService` (`com.br.lfp.jujubas.cliente.service.ClienteService`)

| Operação | Transação | Fluxo de Segurança e Domínio |
|---|---|---|
| `criar(ClienteRequest)` | `@Transactional` | Obtém `Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference()`, constrói `Cliente` com `ativo = true`, persiste via `save(...)` e retorna `ClienteResponse.from(...)`. |
| `listar(String busca)` | `@Transactional(readOnly = true)` | Obtém `Long usuarioId = authenticatedUserProvider.getCurrentUserId()`; se `busca == null \|\| busca.isBlank()` chama `findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(usuarioId)`, senão chama `buscarAtivasPorUsuarioETermo(usuarioId, busca.trim())`; mapeia para `List<ClienteResponse>`. |
| `buscarPorId(Long id)` | `@Transactional(readOnly = true)` | Obtém `usuarioId = authenticatedUserProvider.getCurrentUserId()`; resolve `DomainOwnershipGuard.requireOwned(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(id, usuarioId), "Cliente")` (`404` se ausente, inativa ou de outra profissional). |
| `atualizar(Long id, ClienteRequest)` | `@Transactional` | Busca via `buscarClienteAtivaDoUsuario(id)`, atualiza `nome`, `telefone`, `dataNascimento`, `observacoesGerais` (sem alterar `usuario` nem `ativo`) e retorna `ClienteResponse.from(...)`. |
| `inativar(Long id)` | `@Transactional` | Busca via `buscarClienteAtivaDoUsuario(id)` e chama `cliente.inativar()`, persistindo `ativo = false`. |
