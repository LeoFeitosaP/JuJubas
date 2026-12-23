# Research & Technical Decisions: Ficha Técnica e Histórico Cronológico por Cliente

**Feature**: `009-ficha-tecnica-historico-cliente` | **Card**: `[S3-04]` | **Date**: `2026-12-23` | **Branch**: `feature/funcoes-iniciais`

Consolidação das decisões técnicas da Phase 0 para implementar o salvamento/edição de `anotacoesTecnicas` e a consulta do histórico cronológico completo (ficha técnica) por cliente com isolamento estrito por cabeleireira autenticada e zero dependências circulares entre `agenda` e `cliente`. Não restam pendências (`NEEDS CLARIFICATION`).

---

## R1 — Contratos REST dedicados e parâmetros opcionais de filtro

- **Decision**: Expor dois endpoints REST de intenção explícita:
  - `PATCH /atendimentos/{id}/anotacoes-tecnicas` (no `AtendimentoController`): corpo JSON obrigatório `AtualizarAnotacoesTecnicasRequest(String anotacoesTecnicas)` retornando HTTP `200 OK` com `AtendimentoResponse`.
  - `GET /clientes/{clienteId}/historico` (no novo `ClienteHistoricoController`): parâmetros de query opcionais `status` (`StatusAtendimento`: `AGENDADO`, `CONCLUIDO`, `CANCELADO`) e `apenasComAnotacoes` (`Boolean`, omitido ou `false` = sem restrição; `true` = apenas atendimentos com `anotacoesTecnicas` preenchida e não composta apenas por espaços), retornando HTTP `200 OK` com `List<HistoricoAtendimentoClienteResponse>` ordenado por `dataHora DESC, id DESC` (ou `[]` quando não houver registros correspondentes para a cliente válida).
- **Rationale**:
  - Separa semanticamente a edição de ficha técnica pós-atendimento das transições de ciclo de vida (`PATCH /atendimentos/{id}/concluir` e `/cancelar` de `[S3-03]`).
  - Mantém o histórico pronto para consumo pelo perfil/modal de cliente no frontend (`[S5-04]`) sob o recurso natural `/clientes/{clienteId}/historico`, com comportamento padrão retornando todo o histórico cronológico decrescente e filtros opcionais combináveis.
  - Exigir corpo JSON no `PATCH /atendimentos/{id}/anotacoes-tecnicas` evita ambiguidade entre omissão de payload e intenção explícita de limpar o campo (enviando `{"anotacoesTecnicas": null}` ou `""`).
- **Alternatives considered**:
  - `PATCH /atendimentos/{id}/ficha-tecnica` e `GET /clientes/{clienteId}/ficha-tecnica`: semânticos, porém `/anotacoes-tecnicas` espelha diretamente o nome do campo da entidade (`anotacoes_tecnicas`) e `/historico` comunica claramente a lista cronológica completa de atendimentos (com ou sem anotações). Descartados aliases duplicados para manter o contrato OpenAPI simples (Pragmatismo de MVP).
  - Paginação obrigatória em `/historico`: não solicitada neste card; o volume típico de atendimentos por cliente em um salão é pequeno e `[S5-04]` espera uma timeline cronológica pronta. Pode ser adicionada em evolução futura caso necessário.

---

## R2 — Zero dependências circulares entre `agenda` e `cliente`

- **Decision**: Posicionar o novo `ClienteHistoricoController` (`@RestController` com `@RequestMapping("/clientes")` e `@GetMapping("/{clienteId}/historico")`) dentro do pacote `com.br.lfp.jujubas.agenda.controller`, documentado no OpenAPI com `@Tag(name = "Clientes", ...)` (agrupando a visão no recurso de cliente) ou com `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`.
- **Rationale**:
  - O Spring MVC despacha sem conflito `/clientes/{id}` para `ClienteController` (`cliente.controller`) e `/clientes/{clienteId}/historico` para `ClienteHistoricoController` (`agenda.controller`).
  - Preserva um grafo acíclico estrito (DAG) entre os módulos do Monólito Modular: `agenda -> {cliente, catalogo, auth}` e `cliente -> auth` exclusivamente — **zero** imports de `cliente -> agenda`.
  - Evita criar interfaces/adapters artificiais ou duplicar DTOs/enums (`StatusAtendimento`, `ItemAtendimentoResponse`) apenas para inverter a dependência.
  - Não quebra nenhuma suíte existente `@WebMvcTest(controllers = ClienteController.class)` em `src/test/java/com/br/lfp/jujubas/cliente/`.
- **Alternatives considered**:
  - Adicionar `@GetMapping("/{clienteId}/historico")` no `ClienteController` injetando `AtendimentoService` ou `AtendimentoRepository`: criaria dependência circular `cliente <-> agenda` e quebraria todos os testes `@WebMvcTest(ClienteController.class)` existentes. Descartado.
  - Criar uma porta `HistoricoAtendimentoQueryPort` no módulo `cliente` implementada pelo módulo `agenda`: adiciona boilerplate de inversão de dependência e duplicação de DTOs/enum de status, contrariando o Pragmatismo de MVP da Constituição. Descartado.

---

## R3 — Encapsulamento de domínio e preservação semântica na conclusão (`[S3-03]`)

- **Decision**: Centralizar as regras de normalização e mutação de `anotacoesTecnicas` na própria entidade `Atendimento` (`agenda.entity`):
  - Novo método auxiliar privado `normalizarAnotacoesTecnicas(String valor)`: retorna `valor.trim()` quando `valor != null && !valor.isBlank()`, ou `null` caso contrário.
  - Novo método público `atualizarAnotacoesTecnicas(String anotacoesTecnicas)`: atribui `this.anotacoesTecnicas = normalizarAnotacoesTecnicas(anotacoesTecnicas)`, funcionando em qualquer situação (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) sem alterar `status`, `dataHora`, `cliente`, `usuario`, `itens`, `precoPraticado` nem `valorTotal`.
  - Refinamento em `concluir(String anotacoesTecnicas)`: mantém a validação de transição para `CONCLUIDO`; quando `anotacoesTecnicas != null`, atribui `normalizarAnotacoesTecnicas(anotacoesTecnicas)`; quando `anotacoesTecnicas == null` (corpo ausente ou `{}`), **preserva** o valor pré-existente de `this.anotacoesTecnicas`.
- **Rationale**:
  - Atende à distinção semântica explícita da especificação (`US1`, `FR-002`, `FR-003`): na operação dedicada de edição, `null`/`""`/espaços limpam explicitamente as anotações; já na conclusão (`[S3-03]`), omitir o campo não apaga anotações previamente salvas (e enviar `""`/espaços limpa explícitamente).
  - Mantém 100% de compatibilidade com todos os testes existentes de `[S3-03]` (`AtendimentoStatusTransitionDomainTest`, `AtendimentoStatusTransitionServiceTest`, `AtendimentoStatusTransitionContractTest`), pois nos cenários sem anotação prévia `this.anotacoesTecnicas` já é `null` e permanece `null`.
  - Permite testar integralmente as invariantes de domínio sem subir contexto Spring.
- **Alternatives considered**:
  - Sempre sobrescrever `this.anotacoesTecnicas = null` em `concluir(null)`: causaria perda silenciosa de fórmulas pré-anotadas quando a cabeleireira conclui um atendimento sem reenviar o campo. Descartado.
  - Aplicar normalização apenas no `AtendimentoService`: espalharia regras de negócio fora do agregado. Descartado.

---

## R4 — DTOs dedicados sem expor entidades JPA

- **Decision**:
  - Novo DTO de entrada `AtualizarAnotacoesTecnicasRequest(String anotacoesTecnicas)` (Java `record`) em `com.br.lfp.jujubas.agenda.dto`, sem `@Size` arbitrário (compatível com a coluna `TEXT` do PostgreSQL).
  - Novo DTO de saída `HistoricoAtendimentoClienteResponse(Long id, LocalDateTime dataHora, StatusAtendimento status, BigDecimal valorTotal, String anotacoesTecnicas, List<ItemAtendimentoResponse> itens)` (Java `record`) em `com.br.lfp.jujubas.agenda.dto`, com factory estática `from(Atendimento)` que ordena `itens` deterministicamente por `ItemAtendimento::getId` crescente (`Comparator.nullsLast(Comparator.naturalOrder())`) e reutiliza `ItemAtendimentoResponse` (`id`, `servicoId`, `categoria`, `nomeVariacao`, `precoPraticado`).
  - Reutilizar `AtendimentoResponse` como saída de `PATCH /atendimentos/{id}/anotacoes-tecnicas`.
- **Rationale**:
  - Cumpre a Constituição (DTOs obrigatórios, nenhuma entidade JPA exposta nem dados da proprietária vazados).
  - Omite `cliente` redundante em cada item do histórico (pois o `clienteId` já identifica a consulta), reduzindo payload para `[S5-04]` enquanto preserva 100% dos campos exigidos (`id`, `dataHora`, `status`, `valorTotal`, `anotacoesTecnicas` e `itens` com `categoria`, `nomeVariacao` e `precoPraticado`).
  - Garante ordenação determinística dos procedimentos em cada registro do histórico, idêntica a `AtendimentoResponse.from(Atendimento)`.
- **Alternatives considered**:
  - Reutilizar `AtendimentoResponse` em `GET /clientes/{clienteId}/historico`: repetiria `cliente` (nome, telefone, id) em todos os N registros do histórico. Descartado em favor de DTO dedicado mais limpo e enxuto.
  - Criar um DTO de item separado para histórico: duplicaria `ItemAtendimentoResponse`, que já possui exatamente `id`, `servicoId`, `categoria`, `nomeVariacao` e `precoPraticado`. Descartado.

---

## R5 — Consultas JPQL consolidadas anti-`N+1` e segurança de tipagem no PostgreSQL

- **Decision**: Adicionar 4 consultas JPQL explícitas e fortemente tipadas no `AtendimentoRepository` (`agenda.repository`), todas utilizando `SELECT DISTINCT a FROM Atendimento a LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico`:
  1. `findHistoricoWithItensByClienteIdAndUsuarioId(Long clienteId, Long usuarioId)` — todos os atendimentos da cliente.
  2. `findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(Long clienteId, Long usuarioId, StatusAtendimento status)` — filtrado por status.
  3. `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(Long clienteId, Long usuarioId)` — filtrado por `a.anotacoesTecnicas IS NOT NULL AND TRIM(a.anotacoesTecnicas) <> ''`.
  4. `findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(Long clienteId, Long usuarioId, StatusAtendimento status)` — ambos os filtros combinados.
  - Todas aplicam `WHERE a.usuario.id = :usuarioId AND a.cliente.id = :clienteId ... ORDER BY a.dataHora DESC, a.id DESC`.
- **Rationale**:
  - Carrega atendimentos + itens + serviços em **1 única query SQL**, eliminando qualquer problema `N+1` e funcionando com segurança sob `spring.jpa.open-in-view=false`.
  - Evita o erro clássico do driver JDBC PostgreSQL ao tentar fazer bind de parâmetro `null` em cláusulas JPQL do tipo `(:status IS NULL OR a.status = :status)` com enum/varchar.
  - Usa `LEFT JOIN FETCH` (em vez de `INNER JOIN FETCH`) para não omitir atendimentos legados que eventualmente não tenham itens vinculados.
  - Inclui `DISTINCT` para deduplicar linhas pai produzidas pelo join de coleção `itens` no Hibernate/SQL.
  - Ordenação `ORDER BY a.dataHora DESC, a.id DESC` garante critério determinístico de desempate (registro mais recente primeiro).
- **Alternatives considered**:
  - Query única com `(:status IS NULL OR a.status = :status)`: propensa a falha de inferência de tipo no PostgreSQL quando `status == null`. Descartada.
  - `JpaSpecificationExecutor` dinâmico: exigiria cuidado extra com `fetch` + `distinct` e adicionaria complexidade desnecessária para apenas 2 filtros booleanos/enum (4 combinações fixas). Descartado.
  - `@EntityGraph(attributePaths = {"itens", "itens.servico"})`: funciona, mas manter o padrão `JOIN FETCH` explícito usado em `findAllWithDetalhesByUsuarioId*` e `findWithDetalhesByIdAndUsuarioId` no mesmo `AtendimentoRepository` preserva consistência e legibilidade total das queries. Descartado.

---

## R6 — Isolamento de domínio em defesa em profundidade e tratamento global de erros

- **Decision**:
  - Em `AtendimentoService.atualizarAnotacoesTecnicas(Long id, AtualizarAnotacoesTecnicasRequest request)` (`@Transactional`): buscar via `atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId)` + `domainOwnershipGuard.requireOwned(..., "Atendimento")`. Atendimento inexistente ou de outra cabeleireira ⇒ `404 Not Found` uniforme (anti-enumeração).
  - Em `AtendimentoService.listarHistoricoPorCliente(Long clienteId, StatusAtendimento status, Boolean apenasComAnotacoes)` (`@Transactional(readOnly = true)`):
    1. Validar **primeiro** que a cliente existe e pertence à cabeleireira autenticada via `clienteRepository.findByIdAndUsuarioId(clienteId, usuarioId)` + `domainOwnershipGuard.requireOwned(..., "Cliente")` (sem exigir `ativo = true`, preservando o histórico de clientes inativadas logicamente). Cliente inexistente ou alheia ⇒ `404 Not Found` uniforme.
    2. Executar a query JPQL apropriada no `AtendimentoRepository` filtrando **explicitamente** por `clienteId` **e** `usuarioId` (defesa em profundidade).
  - Expandir `AtendimentoExceptionHandler` para `@RestControllerAdvice(assignableTypes = { AtendimentoController.class, ClienteHistoricoController.class })` mantendo `@Order(Ordered.HIGHEST_PRECEDENCE)`, garantindo HTTP `400 Bad Request` padronizado (`ApiErrorResponse`) para `MethodArgumentTypeMismatchException` (ex.: `clienteId` não numérico, `status` desconhecido ou `apenasComAnotacoes` inválido), complementado pelo `GlobalSecurityExceptionHandler` (`HttpMessageNotReadableException` → `400`, `DomainResourceNotFoundException` → `404`, `HttpMediaTypeNotSupportedException` → `415`).
- **Rationale**:
  - Reutiliza `ClienteRepository.findByIdAndUsuarioId` (já existente no repositório) em vez de `findByIdAndUsuarioIdAndAtivoTrue`, atendendo ao edge case de cliente inativada logicamente manter histórico consultável.
  - Garante zero vazamento de existência de clientes/atendimentos alheios (anti-enumeração `404`) e zero `500 Internal Server Error` em fluxos previstos.
  - Mantém o `AtendimentoExceptionHandler` escopado explicitamente aos controllers do módulo `agenda`.
- **Alternatives considered**:
  - Consultar apenas `atendimentoRepository.findHistorico...` sem validar `clienteRepository.findByIdAndUsuarioId` antes: impediria distinguir "cliente válida sem atendimentos (`200 []`)" de "cliente inexistente ou de outra cabeleireira (`404`)". Descartado.
  - Usar `findByIdAndUsuarioIdAndAtivoTrue`: bloquearia indevidamente a consulta do histórico de uma cliente inativada logicamente. Descartado.
  - Retornar `403 Forbidden` em acesso cruzado: quebraria o padrão anti-enumeração adotado em `[S2-01]`, `[S2-02]`, `[S2-03]`, `[S3-01]`, `[S3-02]` e `[S3-03]`, que usam uniformemente `404 Not Found` via `DomainOwnershipGuard`. Descartado.

---

## R7 — Schema, Flyway, dependências e segurança

- **Decision**: Não alterar `backend/pom.xml`, não criar nova migration Flyway e não alterar `SecurityConfig.java`.
- **Rationale**:
  - `V1__criar_tabelas_iniciais.sql` já define `atendimento.anotacoes_tecnicas TEXT`, `atendimento.status VARCHAR(50)` com `CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO'))`, `atendimento.usuario_id`, `atendimento.cliente_id`, `atendimento.data_hora`, `item_atendimento.preco_praticado` e `idx_atendimento_usuario`.
  - `SecurityConfig.java` já permite `GET` e `PATCH` no CORS e exige autenticação JWT stateless em `anyRequest().authenticated()` (`401 Unauthorized` para token ausente, inválido ou expirado).
  - Nota de evolução futura (fora do escopo desta entrega): caso o volume de atendimentos cresça significativamente em produção, um índice composto `CREATE INDEX idx_atendimento_usuario_cliente_data ON atendimento (usuario_id, cliente_id, data_hora DESC, id DESC);` pode ser adicionado via migration futura sem alterar código.
- **Alternatives considered**:
  - Criar migration `V4` apenas para índice composto agora: desnecessário para o volume atual do MVP e evita alterar schema sem evidência de gargalo. Descartado.

---

## R8 — Estratégia de testes automatizados espelhados no módulo `agenda`

- **Decision**: Criar quatro novas classes de teste em `backend/src/test/java/com/br/lfp/jujubas/agenda/` espelhando os pacotes de produção (`entity`, `service`, `repository`, `controller`), usando apenas as dependências já existentes no `pom.xml` (JUnit 5, Mockito, `@WebMvcTest`, `JwtService`/`SecurityConfig`), mantendo todas as suítes existentes de `[S3-01]`, `[S3-02]`, `[S3-03]` e `cliente/` inalteradas e verdes:
  1. `agenda/entity/AtendimentoFichaTecnicaDomainTest`: `atualizarAnotacoesTecnicas` (texto simples, longo com múltiplas linhas/acentos/proporções/caracteres especiais, `trim`, `null`/vazio/espaços ⇒ `null`), edição em `AGENDADO`/`CONCLUIDO`/`CANCELADO` preservando status/dataHora/cliente/itens/precoPraticado/valorTotal, e refinamento de `concluir(null)` preservando anotações pré-existentes vs `concluir(texto)` substituindo vs `concluir("   ")` limpando.
  2. `agenda/service/AtendimentoFichaTecnicaServiceTest`: `@Transactional` (read-write) em `atualizarAnotacoesTecnicas` e `@Transactional(readOnly = true)` em `listarHistoricoPorCliente`; seleção exata de cada uma das 4 queries do `AtendimentoRepository` conforme `status` e `apenasComAnotacoes`; cliente sem atendimentos ⇒ `[]`; cliente inativada logicamente continuando consultável; isolamento/defesa em profundidade (valida `clienteRepository.findByIdAndUsuarioId` **antes** de consultar atendimentos; `404` anti-enumeração para cliente ou atendimento alheio/inexistente sem chamar `save` nem query de atendimentos).
  3. `agenda/repository/AtendimentoHistoricoQueryContractTest`: validação via reflexão/inspeção das anotações `@Query` nos 4 novos métodos do `AtendimentoRepository` garantindo presença de `DISTINCT`, `LEFT JOIN FETCH a.itens`, `LEFT JOIN FETCH i.servico`, filtros explícitos `a.usuario.id = :usuarioId` e `a.cliente.id = :clienteId`, filtro de anotações preenchidas nos métodos `ComAnotacoes`, filtro de `a.status = :status` nos métodos `AndStatus` e ordenação `ORDER BY a.dataHora DESC, a.id DESC` (padrão sem exigir Docker/H2).
  4. `agenda/controller/AtendimentoFichaTecnicaContractTest`: `@WebMvcTest(controllers = { AtendimentoController.class, ClienteHistoricoController.class })` com JWT real, cobrindo `PATCH /atendimentos/{id}/anotacoes-tecnicas` (200 com texto longo, edição pós-conclusão, limpeza com `null`/`""`/espaços; 400 JSON malformado/corpo ausente/`id` inválido; 401 sem token/inválido/expirado; 404 anti-enumeração) e `GET /clientes/{clienteId}/historico` (200 ordenado decrescente com itens e `precoPraticado`, 200 `[]` cliente sem histórico, 200 com filtros `status`, `apenasComAnotacoes` e combinados, 400 `clienteId`/`status`/`apenasComAnotacoes` inválidos, 401 sem token/inválido/expirado, 404 anti-enumeração cliente inexistente/alheia).
- **Rationale**:
  - Alinha-se ao padrão consolidado em `[S3-02]` e `[S3-03]` (sem adicionar H2 ou Testcontainers; Custo Zero e execução rápida no Windows).
  - Cobre unitariamente regras de domínio, orquestração/isolamento no serviço, contratos das queries JPQL anti-`N+1` e contratos HTTP/segurança/erros na camada web.
- **Alternatives considered**:
  - Adicionar Testcontainers PostgreSQL ou H2 ao `pom.xml`: introduziria novas dependências fora do escopo e exigiria Docker ativo no ambiente local. Descartado.
