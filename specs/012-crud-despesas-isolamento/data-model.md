# Data Model: CRUD Completo de Despesas do Salão (`[S4-03]`)

**Feature**: `012-crud-despesas-isolamento` | **Date**: `2026-12-24` | **Plan**: [plan.md](./plan.md)

Este documento descreve a entidade persistida existente, os DTOs de entrada e saída, as exceções, as consultas JPQL do repositório, a matriz de validação/erros e o grafo de dependências do módulo `financeiro`.

---

## 1. Entidade Persistida (Existente — Inalterada)

### `Despesa` (`com.br.lfp.jujubas.financeiro.entity.Despesa` → tabela `despesa`)

| Campo Java | Coluna SQL | Tipo Java / PostgreSQL | Restrições Existentes | Observações |
|---|---|---|---|---|
| `id` | `id` | `Long` / `BIGINT GENERATED ALWAYS AS IDENTITY` | `PRIMARY KEY` | Chave primária gerada pelo banco. |
| `usuario` | `usuario_id` | `Usuario` / `BIGINT` | `NOT NULL`, `FK -> usuario(id) ON DELETE CASCADE`, `FetchType.LAZY` | Cabeleireira proprietária; nunca exposta em DTOs. |
| `descricao` | `descricao` | `String` / `VARCHAR(255)` | `NOT NULL`, `@NotBlank`, `@Size(max = 255)` | Descrição do gasto operacional. |
| `valor` | `valor` | `BigDecimal` / `NUMERIC(10, 2)` | `NOT NULL`, `@Positive`, `@Digits(integer = 8, fraction = 2)` | Precisão monetária exata de centavos. |
| `data` | `data` | `LocalDate` / `DATE` | `NOT NULL` | Data calendário do lançamento (sem horário). |
| `categoria` | `categoria` | `String` / `VARCHAR(100)` | `NULL` no banco, `@Size(max = 100)` na entidade | Mantida anulável na entidade para preservar `DomainEntitiesMappingTest` (`despesaSemCategoria`) e evitar migrations; **obrigatória** no DTO `DespesaRequest`. |

**Índice existente** (`V1__criar_tabelas_iniciais.sql`): `idx_despesa_usuario ON despesa (usuario_id)`.  
**Migrations Flyway necessárias**: **nenhuma** (`V1`–`V3` inalteradas; compatível com `spring.jpa.hibernate.ddl-auto=validate`).  
**Estratégia de exclusão**: **física (definitiva)** — nenhuma outra tabela possui FK para `despesa`.

---

## 2. DTOs de Entrada e Saída (`com.br.lfp.jujubas.financeiro.dto`)

### `DespesaRequest` (record de entrada para `POST /despesas` e `PUT /despesas/{id}`)

| Campo | Tipo | Bean Validation | Mensagem | Normalização no `DespesaService` |
|---|---|---|---|---|
| `descricao` | `String` | `@NotBlank`, `@Size(max = 255)` | `"Descrição da despesa é obrigatória."` / `"Descrição da despesa deve ter no máximo 255 caracteres."` | `descricao.trim()` |
| `valor` | `BigDecimal` | `@NotNull`, `@DecimalMin(value = "0.01")`, `@Digits(integer = 8, fraction = 2)` | `"Valor da despesa é obrigatório."` / `"Valor da despesa deve ser maior que zero."` / `"Valor da despesa deve ter no máximo 8 dígitos inteiros e 2 casas decimais."` | `valor.setScale(2, RoundingMode.UNNECESSARY)` |
| `data` | `LocalDate` | `@NotNull` | `"Data da despesa é obrigatória."` | Mantida como `LocalDate` (ISO-8601 `yyyy-MM-dd`). Qualquer data válida (passada, atual ou futura) é aceita. |
| `categoria` | `String` | `@NotBlank`, `@Size(max = 100)` | `"Categoria da despesa é obrigatória."` / `"Categoria da despesa deve ter no máximo 100 caracteres."` | `categoria.trim()` |

> Qualquer propriedade extra como `usuarioId` ou `usuario` eventualmente enviada no JSON é ignorada; a proprietária é sempre obtida de `AuthenticatedUserProvider.getCurrentUserReference()` na criação e preservada na atualização.

### `DespesaResponse` (record de saída para `POST`, `GET` e `PUT`)

| Campo | Tipo | Origem |
|---|---|---|
| `id` | `Long` | `despesa.getId()` |
| `descricao` | `String` | `despesa.getDescricao()` |
| `valor` | `BigDecimal` | `despesa.getValor()` |
| `data` | `LocalDate` | `despesa.getData()` |
| `categoria` | `String` | `despesa.getCategoria()` |

Método fábrica: `public static DespesaResponse from(Despesa despesa)`.  
Campos deliberadamente omitidos: `usuario`, `usuarioId` (entidade `Usuario` nunca é serializada nem carregada).

---

## 3. Exceções e Tratamento (`com.br.lfp.jujubas.financeiro.exception`)

- **`InvalidDespesaFilterException`**: estende `RuntimeException`, lançada pelo `DespesaService` quando `inicio != null && fim != null && inicio.isAfter(fim)` (mensagem: `"Data inicial não pode ser posterior à data final."`).
- **`DespesaExceptionHandler`**: `@RestControllerAdvice(assignableTypes = DespesaController.class)` + `@Order(Ordered.HIGHEST_PRECEDENCE)`:
  - `InvalidDespesaFilterException` → `400 Bad Request` (`ApiErrorResponse`).
  - `MethodArgumentTypeMismatchException` → `400 Bad Request` (`ApiErrorResponse` com mensagem `"Parâmetro inválido: " + ex.getName() + "."`).

---

## 4. Repositório (`com.br.lfp.jujubas.financeiro.repository.DespesaRepository`)

### Métodos Legados Preservados (compatibilidade com `MultiTenantDomainIsolationTest`)

- `List<Despesa> findAllByUsuarioId(Long usuarioId)`
- `Optional<Despesa> findByIdAndUsuarioId(Long id, Long usuarioId)`
- `boolean existsByIdAndUsuarioId(Long id, Long usuarioId)`
- `void deleteByIdAndUsuarioId(Long id, Long usuarioId)`

### Novas Queries JPQL Tipadas (PostgreSQL-safe, ordenação `d.data DESC, d.id DESC`)

Todas filtram explicitamente por `d.usuario.id = :usuarioId` e usam `LOWER(d.categoria) = LOWER(:categoria)` quando `categoria` é informada:

| # | Combinação de Filtros | Método | Cláusulas `WHERE` (além de `d.usuario.id = :usuarioId`) |
|---|---|---|---|
| 1 | Nenhum | `findAllByUsuarioIdOrderByDataDesc(Long usuarioId)` | *(nenhuma)* |
| 2 | `inicio` | `findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(Long usuarioId, LocalDate inicio)` | `d.data >= :inicio` |
| 3 | `fim` | `findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(Long usuarioId, LocalDate fim)` | `d.data <= :fim` |
| 4 | `inicio` + `fim` | `findAllByUsuarioIdAndPeriodoOrderByDataDesc(Long usuarioId, LocalDate inicio, LocalDate fim)` | `d.data >= :inicio AND d.data <= :fim` |
| 5 | `categoria` | `findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(Long usuarioId, String categoria)` | `LOWER(d.categoria) = LOWER(:categoria)` |
| 6 | `inicio` + `categoria` | `findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(Long usuarioId, LocalDate inicio, String categoria)` | `d.data >= :inicio AND LOWER(d.categoria) = LOWER(:categoria)` |
| 7 | `fim` + `categoria` | `findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(Long usuarioId, LocalDate fim, String categoria)` | `d.data <= :fim AND LOWER(d.categoria) = LOWER(:categoria)` |
| 8 | `inicio` + `fim` + `categoria` | `findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(Long usuarioId, LocalDate inicio, LocalDate fim, String categoria)` | `d.data >= :inicio AND d.data <= :fim AND LOWER(d.categoria) = LOWER(:categoria)` |

**Regras de normalização na listagem (`DespesaService.listar`)**:
- `categoria`: `null` ou `isBlank()` → `null`; caso contrário → `categoria.trim()`.
- `inicio` e `fim`: se ambos não nulos e `inicio.isAfter(fim)` → lança `InvalidDespesaFilterException`.

---

## 5. Matriz de Validação e Respostas HTTP

| Cenário | HTTP | Handler | Corpo |
|---|---|---|---|
| Criação válida (`POST /despesas`) | `201 Created` | `DespesaController` | `DespesaResponse` + header `Location: /despesas/{id}` |
| Listagem válida (`GET /despesas`, inclusive vazia) | `200 OK` | `DespesaController` | `DespesaResponse[]` |
| Detalhe / atualização válidos (`GET`/`PUT /despesas/{id}`) | `200 OK` | `DespesaController` | `DespesaResponse` |
| Exclusão válida (`DELETE /despesas/{id}`) | `204 No Content` | `DespesaController` | *(vazio)* |
| Campos obrigatórios nulos/em branco, tamanho excedido, `valor <= 0`, > 2 decimais ou > 8 dígitos inteiros | `400 Bad Request` | `GlobalSecurityExceptionHandler` | `ApiErrorResponse` com `fieldErrors` |
| JSON malformado ou formato inválido para `valor`/`data` no body | `400 Bad Request` | `GlobalSecurityExceptionHandler` | `ApiErrorResponse` |
| `inicio > fim` na listagem | `400 Bad Request` | `DespesaExceptionHandler` | `ApiErrorResponse` |
| `id` não numérico ou `inicio`/`fim` malformados na query/path | `400 Bad Request` | `DespesaExceptionHandler` | `ApiErrorResponse` |
| Token JWT ausente, malformado, assinatura inválida ou expirado | `401 Unauthorized` | `RestAuthenticationEntryPoint` | `ApiErrorResponse` |
| Acesso negado pelo filtro de segurança | `403 Forbidden` | `RestAccessDeniedHandler` | `ApiErrorResponse` |
| ID inexistente, já excluído ou pertencente a outra cabeleireira (`GET`/`PUT`/`DELETE`) | `404 Not Found` | `GlobalSecurityExceptionHandler` (`DomainResourceNotFoundException`) | `ApiErrorResponse` (anti-enumeração) |

---

## 6. Grafo de Dependências do Módulo

```mermaid
flowchart LR
    C["DespesaController (financeiro.controller)"] --> S["DespesaService (financeiro.service)"]
    S --> R["DespesaRepository (financeiro.repository)"]
    S --> A1["AuthenticatedUserProvider (auth.security)"]
    S --> A2["DomainOwnershipGuard (auth.security)"]
    S --> E["InvalidDespesaFilterException (financeiro.exception)"]
    R --> EN["Despesa (financeiro.entity)"]
    EN --> U["Usuario (auth.entity)"]
    H["DespesaExceptionHandler (financeiro.exception)"] --> C
    H --> ERR["ApiErrorResponse (auth.dto)"]
```

Zero ciclos; `auth`, `cliente`, `catalogo` e `agenda` permanecem inalterados.
