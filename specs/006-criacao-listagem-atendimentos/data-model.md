# Modelo de Dados e Contratos Internos: Módulo `agenda`

**Feature**: `006-criacao-listagem-atendimentos` | **Card**: `[S3-01]` | **Data**: 2026-12-21  
**Spec**: [spec.md](./spec.md) | **Pesquisa**: [research.md](./research.md)

---

## 1. Esquema PostgreSQL Existente (Flyway)

As migrations existentes (`V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql` e `V3__adicionar_ativo_servico.sql`) permanecem integralmente preservadas. **Nenhuma nova migration Flyway é necessária** para o card `[S3-01]`.

| Tabela / Índice | Colunas / Restrições Principais (`V1__criar_tabelas_iniciais.sql`) | Papel em `[S3-01]` |
|---|---|---|
| `atendimento` | `id BIGINT IDENTITY PK`, `usuario_id BIGINT NOT NULL FK(usuario)`, `cliente_id BIGINT NOT NULL FK(cliente)`, `data_hora TIMESTAMP NOT NULL`, `status VARCHAR(50) NOT NULL DEFAULT 'AGENDADO'`, `valor_total NUMERIC(10, 2) NOT NULL DEFAULT 0.00`, `anotacoes_tecnicas TEXT`, `chk_atendimento_status` | Persiste cada agendamento vinculado à cabeleireira autenticada e à cliente |
| `item_atendimento` | `id BIGINT IDENTITY PK`, `atendimento_id BIGINT NOT NULL FK(atendimento) ON DELETE CASCADE`, `servico_id BIGINT NOT NULL FK(servico)`, `preco_praticado NUMERIC(10, 2) NOT NULL` | Persiste os serviços vinculados ao atendimento e preserva o preço praticado inicial |
| `idx_atendimento_usuario` | `CREATE INDEX idx_atendimento_usuario ON atendimento (usuario_id);` | Acelera consultas da agenda filtradas pela cabeleireira proprietária |

- **Compatibilidade com Hibernate**: `spring.jpa.hibernate.ddl-auto=validate` valida integralmente o mapeamento existente sem alterações de schema.

---

## 2. Entidades JPA Existentes (`com.br.lfp.jujubas.agenda.entity`)

Nenhuma alteração estrutural é exigida nas entidades abaixo.

### 2.1 `Atendimento` (`atendimento`)

| Atributo Java | Coluna SQL | Tipo | Restrições / Anotações | Observações |
|---|---|---|---|---|
| `id` | `id` | `Long` | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` | Identificador único gerado pelo banco |
| `usuario` | `usuario_id` | `Usuario` | `@NotNull`, `@ManyToOne(fetch = LAZY, optional = false)`, `@JoinColumn(name = "usuario_id", nullable = false)` | Proprietária obrigatória obtida do JWT |
| `cliente` | `cliente_id` | `Cliente` | `@NotNull`, `@ManyToOne(fetch = LAZY, optional = false)`, `@JoinColumn(name = "cliente_id", nullable = false)` | Cliente obrigatória (deve estar ativa e pertencer à usuária na criação) |
| `dataHora` | `data_hora` | `LocalDateTime` | `@NotNull`, `@Column(name = "data_hora", nullable = false)` | Data e hora marcadas para o atendimento |
| `status` | `status` | `StatusAtendimento` | `@Builder.Default`, `@NotNull`, `@Enumerated(EnumType.STRING)`, `length = 50` | Obrigatoriamente `AGENDADO` na criação |
| `valorTotal` | `valor_total` | `BigDecimal` | `@Builder.Default`, `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)`, `precision = 10, scale = 2` | Soma exata dos `precoPraticado` dos itens (escala 2) |
| `anotacoesTecnicas` | `anotacoes_tecnicas` | `String` | `@Column(name = "anotacoes_tecnicas", columnDefinition = "TEXT")` | Reservado para ficha técnica (`[S3-04]`) |
| `itens` | — | `List<ItemAtendimento>` | `@Builder.Default`, `@OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)` | Sincronizado via `adicionarItem(...)` / `removerItem(...)` |

- **Métodos auxiliares já existentes**: `adicionarItem(ItemAtendimento)`, `removerItem(ItemAtendimento)` e `@PrePersist` (fallback para `StatusAtendimento.AGENDADO` e `0.00`).

### 2.2 `ItemAtendimento` (`item_atendimento`)

| Atributo Java | Coluna SQL | Tipo | Restrições / Anotações | Observações |
|---|---|---|---|---|
| `id` | `id` | `Long` | `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` | Identificador único do item |
| `atendimento` | `atendimento_id` | `Atendimento` | `@NotNull`, `@ManyToOne(fetch = LAZY, optional = false)`, `@JoinColumn(name = "atendimento_id", nullable = false)` | Atendimento pai |
| `servico` | `servico_id` | `Servico` | `@NotNull`, `@ManyToOne(fetch = LAZY, optional = false)`, `@JoinColumn(name = "servico_id", nullable = false)` | Serviço do catálogo (deve estar ativo e pertencer à usuária na criação) |
| `precoPraticado` | `preco_praticado` | `BigDecimal` | `@NotNull`, `@PositiveOrZero`, `@Digits(integer = 8, fraction = 2)`, `precision = 10, scale = 2` | Inicializado em `[S3-01]` com `servico.getPrecoPadrao()` (escala 2) |

### 2.3 `StatusAtendimento`

Valores permitidos: `AGENDADO`, `CONCLUIDO`, `CANCELADO`.

---

## 3. Ciclo de Vida e Alinhamento com Evoluções da Semana 3

```text
  [Inexistente]
        │
        │  POST /atendimentos (cabeleireira autenticada) [S3-01]
        ▼
  [AGENDADO]  (status forçado; precoPraticado copiado do catálogo; valorTotal = soma dos itens)
        │
        ├──► Ajuste de precoPraticado / recálculo de valorTotal  [S3-02]
        ├──► Transições para CONCLUIDO / CANCELADO               [S3-03]
        └──► Registro / histórico de anotacoesTecnicas           [S3-04]
```

### Integridade Histórica em Inativações Posteriores

| Situação da `Cliente` ou `Servico` | Permitido em `POST /atendimentos` | Exibido em `GET /atendimentos` e `GET /atendimentos/{id}` |
|---|---|---|
| `ativo = true` e mesma `usuario_id` | Sim | Sim |
| `ativo = false` (inativado antes do agendamento) | Não (`404 Not Found`) | N/A |
| `ativo = false` (inativado **após** o agendamento) | N/A | Sim (leitura histórica preservada com `precoPraticado` original) |
| Pertencente a outra `usuario_id` | Não (`404 Not Found` anti-enumeração) | Não (`404 Not Found` anti-enumeração) |

---

## 4. DTOs do Módulo `agenda` (`com.br.lfp.jujubas.agenda.dto`)

### 4.1 `AtendimentoRequest` (Entrada de Criação)

| Campo | Tipo | Validações Bean Validation | Observações |
|---|---|---|---|
| `clienteId` | `Long` | `@NotNull(message = "Cliente do atendimento é obrigatória.")` | Deve existir, estar ativa e pertencer à usuária autenticada |
| `dataHora` | `LocalDateTime` | `@NotNull(message = "Data e hora do atendimento são obrigatórias.")` | Aceita horários presentes, futuros ou passados (encaixes/retroativos) |
| `servicos` | `List<@NotNull(message = "Item de serviço não pode ser nulo.") @Valid ItemAtendimentoRequest>` | `@NotEmpty(message = "Informe ao menos um serviço para o atendimento.")` | Cada item deve referenciar um serviço ativo do catálogo próprio |

- **Propriedades desconhecidas (ex.: `usuarioId`, `status`)**: ignoradas pelo Jackson (comportamento padrão); `usuario` vem exclusivamente do contexto JWT e `status` é sempre gravado como `StatusAtendimento.AGENDADO`.

### 4.2 `ItemAtendimentoRequest` (Item da Entrada de Criação)

| Campo | Tipo | Validações Bean Validation | Observações |
|---|---|---|---|
| `servicoId` | `Long` | `@NotNull(message = "Identificador do serviço é obrigatório.")` | Estrutura em objeto preparada para receber `precoPraticado` opcional em `[S3-02]` |

### 4.3 `AtendimentoResponse` (Saída de Criação, Listagem e Detalhamento)

| Campo | Tipo | Origem | Observações |
|---|---|---|---|
| `id` | `Long` | `atendimento.getId()` | Identificador único do atendimento |
| `dataHora` | `LocalDateTime` | `atendimento.getDataHora()` | Data e hora do atendimento |
| `status` | `StatusAtendimento` | `atendimento.getStatus()` | `AGENDADO` na criação |
| `valorTotal` | `BigDecimal` | `atendimento.getValorTotal()` | Soma exata dos `precoPraticado` (escala 2) |
| `anotacoesTecnicas` | `String` | `atendimento.getAnotacoesTecnicas()` | Opcional (`null` na criação; usado em `[S3-04]`) |
| `cliente` | `ClienteResumoResponse` | `ClienteResumoResponse.from(atendimento.getCliente())` | Dados essenciais da cliente |
| `itens` | `List<ItemAtendimentoResponse>` | `atendimento.getItens().stream().map(ItemAtendimentoResponse::from).toList()` | Lista de serviços vinculados |

- **Fábrica estática**: `public static AtendimentoResponse from(Atendimento atendimento)`.
- **Campos omitidos intencionalmente**: `usuario` / `usuarioId`, `cliente.ativo`, `servico.ativo` e quaisquer proxies/entidades JPA.

### 4.4 `ClienteResumoResponse`

| Campo | Tipo | Origem |
|---|---|---|
| `id` | `Long` | `cliente.getId()` |
| `nome` | `String` | `cliente.getNome()` |
| `telefone` | `String` | `cliente.getTelefone()` |

### 4.5 `ItemAtendimentoResponse`

| Campo | Tipo | Origem |
|---|---|---|
| `id` | `Long` | `item.getId()` |
| `servicoId` | `Long` | `item.getServico().getId()` |
| `categoria` | `String` | `item.getServico().getCategoria()` |
| `nomeVariacao` | `String` | `item.getServico().getNomeVariacao()` |
| `precoPraticado` | `BigDecimal` | `item.getPrecoPraticado()` (escala 2) |

### 4.6 `ApiErrorResponse` (Reutilizado de `com.br.lfp.jujubas.auth.dto`)

Todas as respostas de erro retornam `ApiErrorResponse` (`timestamp`, `status`, `error`, `message`, `path`, `fieldErrors`) sem stack traces:
- `400 Bad Request`: falhas de Bean Validation (`MethodArgumentNotValidException`), JSON malformado ou tipo incompatível (`HttpMessageNotReadableException`), parâmetro de data ou path inválido (`MethodArgumentTypeMismatchException` via `AtendimentoExceptionHandler`), ou filtro inconsistente/conflitante (`InvalidAgendaFilterException` via `AtendimentoExceptionHandler`).
- `401 Unauthorized`: token ausente, inválido, adulterado ou expirado (`RestAuthenticationEntryPoint` / `AuthenticationCredentialsNotFoundException`).
- `404 Not Found`: cliente, qualquer serviço ou atendimento inexistente, inativo (na criação) ou pertencente a outra cabeleireira (`DomainResourceNotFoundException` via `GlobalSecurityExceptionHandler`).

---

## 5. Contratos de Repositório

### 5.1 `AtendimentoRepository` (`com.br.lfp.jujubas.agenda.repository.AtendimentoRepository`)

**Métodos existentes preservados (`[S2-01]`)**:
- `List<Atendimento> findAllByUsuarioId(Long usuarioId)`
- `Optional<Atendimento> findByIdAndUsuarioId(Long id, Long usuarioId)`
- `boolean existsByIdAndUsuarioId(Long id, Long usuarioId)`
- `void deleteByIdAndUsuarioId(Long id, Long usuarioId)`

**Novos métodos escopados com `JOIN FETCH` e ordenação cronológica (`[S3-01]`)**:

| Método | Consulta JPQL | Uso |
|---|---|---|
| `findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(Long usuarioId)` | `SELECT a FROM Atendimento a JOIN FETCH a.cliente LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico WHERE a.usuario.id = :usuarioId ORDER BY a.dataHora ASC, a.id ASC, i.id ASC` | `GET /atendimentos` sem filtros |
| `findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(Long usuarioId, LocalDateTime inicioInclusivo, LocalDateTime fimExclusivo)` | `SELECT a FROM Atendimento a JOIN FETCH a.cliente LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico WHERE a.usuario.id = :usuarioId AND a.dataHora >= :inicioInclusivo AND a.dataHora < :fimExclusivo ORDER BY a.dataHora ASC, a.id ASC, i.id ASC` | `GET /atendimentos?data=...` ou `?inicio=...&fim=...` com intervalo semiaberto `[início, fimExclusivo)` |
| `findWithDetalhesByIdAndUsuarioId(Long id, Long usuarioId)` | `SELECT a FROM Atendimento a JOIN FETCH a.cliente LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico WHERE a.id = :id AND a.usuario.id = :usuarioId ORDER BY i.id ASC` | `GET /atendimentos/{id}` |

### 5.2 `ItemAtendimentoRepository` (`com.br.lfp.jujubas.agenda.repository.ItemAtendimentoRepository`)

Preservado sem alterações (`findAllByAtendimentoIdAndAtendimentoUsuarioId`, `findByIdAndAtendimentoUsuarioId`).

### 5.3 Consultas Reutilizadas de Outros Módulos (somente leitura)

- `ClienteRepository.findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` (`cliente`)
- `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue(Long id, Long usuarioId)` (`catalogo`)

---

## 6. Orquestração no `AtendimentoService` e Exceções do Módulo `agenda`

### 6.1 `AtendimentoService` (`com.br.lfp.jujubas.agenda.service.AtendimentoService`)

| Operação | Transação | Fluxo de Segurança e Domínio |
|---|---|---|
| `criar(AtendimentoRequest)` | `@Transactional` | Obtém `usuarioId` e `Usuario proprietaria` via `AuthenticatedUserProvider`; valida cliente via `DomainOwnershipGuard.requireOwned(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(...), "Cliente")`; valida todos os serviços em `request.servicos()` usando `Map<Long, Servico>` local (cache da requisição) e `DomainOwnershipGuard.requireOwned(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(...), "Serviço")`; instancia `Atendimento` com `status = StatusAtendimento.AGENDADO`, copia `precoPadrao` (escala 2) para `ItemAtendimento.precoPraticado`, soma em `valorTotal` (escala 2), salva atomicamente e retorna `AtendimentoResponse.from(salvo)`. |
| `listar(LocalDate data, LocalDate inicio, LocalDate fim)` | `@Transactional(readOnly = true)` | Obtém `usuarioId = authenticatedUserProvider.getCurrentUserId()`; valida exclusividade mútua (`data` vs `inicio`/`fim`), completude do intervalo e `inicio <= fim` (lançando `InvalidAgendaFilterException` se inválido); converte `data` para `[data.atStartOfDay(), data.plusDays(1).atStartOfDay())` e `inicio`/`fim` para `[inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay())`; despacha ao `AtendimentoRepository` e mapeia para `List<AtendimentoResponse>`. |
| `buscarPorId(Long id)` | `@Transactional(readOnly = true)` | Obtém `usuarioId = authenticatedUserProvider.getCurrentUserId()`; resolve `DomainOwnershipGuard.requireOwned(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId), "Atendimento")` (`404` se inexistente ou de outra profissional) e retorna `AtendimentoResponse.from(atendimento)`. |

### 6.2 `InvalidAgendaFilterException` e `AtendimentoExceptionHandler` (`com.br.lfp.jujubas.agenda.exception`)

- `InvalidAgendaFilterException extends RuntimeException`: sinaliza filtros inconsistentes ou conflitantes em `GET /atendimentos`.
- `AtendimentoExceptionHandler` (`@RestControllerAdvice(assignableTypes = AtendimentoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`):
  - `@ExceptionHandler(InvalidAgendaFilterException.class)` → `400 Bad Request` com `ApiErrorResponse.of(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI())`.
  - `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` → `400 Bad Request` com `ApiErrorResponse.of(HttpStatus.BAD_REQUEST, "Parâmetro inválido: " + ex.getName() + ".", request.getRequestURI())`.
