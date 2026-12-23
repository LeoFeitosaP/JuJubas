# Research & Technical Decisions: Transições de Status do Atendimento

**Feature**: `008-transicoes-status-atendimento` | **Card**: `[S3-03]` | **Date**: `2026-12-23` | **Branch**: `feature/funcoes-iniciais`

Consolidação das decisões técnicas da Phase 0 para implementar o ciclo de vida (`AGENDADO -> CONCLUIDO / CANCELADO`) com isolamento estrito por cabeleireira no módulo `agenda`. Não restam pendências (`NEEDS CLARIFICATION`).

---

## R1 — Endpoints dedicados vs. endpoint unificado de alteração de status

- **Decision**: Expor dois endpoints REST de intenção explícita no `AtendimentoController`:
  - `PATCH /atendimentos/{id}/concluir` (com corpo opcional `ConcluirAtendimentoRequest`)
  - `PATCH /atendimentos/{id}/cancelar` (sem corpo)
- **Rationale**:
  - O `AtendimentoController` atual possui apenas `POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}` — não existe endpoint unificado `/status` prévio no repositório.
  - Endpoints dedicados expressam diretamente as duas únicas transições permitidas no domínio, evitam payload desnecessário no cancelamento, impedem estruturalmente a tentativa de enviar `status=AGENDADO` em um PATCH e mantêm `anotacoesTecnicas` acoplado exclusivamente à conclusão (compatível com o fluxo pós-atendimento e `[S3-04]`).
- **Alternatives considered**:
  - `PATCH /atendimentos/{id}/status` com `{ "status": "CONCLUIDO", "anotacoesTecnicas": "..." }`: exigiria validação extra para rejeitar `status=AGENDADO` ou `null`, além de expor um campo `anotacoesTecnicas` sem sentido semântico para cancelamento. Descartado por adicionar complexidade de contrato sem ganho para o MVP.

---

## R2 — Encapsulamento da máquina de estados no domínio (`StatusAtendimento` + `Atendimento`)

- **Decision**: Concentrar a tabela de transições permitidas e as operações de mudança de estado nas próprias classes de domínio do módulo `agenda`:
  - `StatusAtendimento.podeTransitarPara(StatusAtendimento destino)`: retorna `true` exclusivamente quando `this == AGENDADO` e `(destino == CONCLUIDO || destino == CANCELADO)`.
  - `Atendimento.concluir(String anotacoesTecnicas)`: valida a transição via `validarTransicaoPara(StatusAtendimento.CONCLUIDO)`, altera `this.status = StatusAtendimento.CONCLUIDO` e aplica a normalização de `anotacoesTecnicas` (se não nula/em branco após `trim()`, grava o texto aparado; caso contrário, mantém `null`).
  - `Atendimento.cancelar()`: valida a transição via `validarTransicaoPara(StatusAtendimento.CANCELADO)` e altera `this.status = StatusAtendimento.CANCELADO`, preservando `anotacoesTecnicas`, `itens`, `precoPraticado` e `valorTotal`.
- **Rationale**:
  - Garante que nenhuma camada (`Service`, futuro listener ou módulo `financeiro`) consiga violar a máquina de estados ao manipular um `Atendimento`.
  - Mantém consistência com `[S3-02]`, que já moveu `ItemAtendimento.registrar(...)` e `Atendimento.recalcularValorTotal()` para as entidades de domínio.
  - Permite testes unitários rápidos e exaustivos da matriz completa (3×3 = 9 combinações) sem subir contexto Spring.
- **Alternatives considered**:
  - Validar `if (atendimento.getStatus() != StatusAtendimento.AGENDADO)` apenas no `AtendimentoService`: duplica regras fora do agregado e permite regressão caso outro serviço altere o atendimento no futuro. Descartado.
  - Tabela de transição em banco ou library de state machine (ex.: Spring Statemachine): over-engineering claro frente à Constituição (Pragmatismo de MVP) para um enum de 3 valores. Descartado.

---

## R3 — Código HTTP `409 Conflict` e exceção de domínio dedicada

- **Decision**: Criar `InvalidAtendimentoStatusTransitionException` (estendendo `RuntimeException`) em `com.br.lfp.jujubas.agenda.exception` e mapeá-la no `AtendimentoExceptionHandler` existente (`@RestControllerAdvice(assignableTypes = AtendimentoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) retornando HTTP `409 Conflict` com `ApiErrorResponse`.
- **Rationale**:
  - `409 Conflict` comunica semanticamente que a requisição é sintaticamente válida e o recurso existe no escopo da usuária, mas o estado atual do recurso impede a transição solicitada.
  - Alinha-se ao `GlobalSecurityExceptionHandler`, que já utiliza `409 Conflict` para conflitos de estado/integridade (`DuplicateEmailException`, `DataIntegrityViolationException`), distinguindo claramente conflito de máquina de estados (`409`) de erro de validação/payload (`400`) e de recurso inexistente/alheio (`404`).
  - Reaproveita o contrato `ApiErrorResponse` e o `AtendimentoExceptionHandler` já existentes, sem vazar stack traces nem gerar `500`.
- **Alternatives considered**:
  - Retornar `400 Bad Request`: confunde regra de estado do recurso no servidor com erro de formato/validação do payload. Descartado.
  - Retornar `422 Unprocessable Entity`: não é utilizado em nenhum outro módulo do projeto. Descartado para manter consistência.

---

## R4 — Precedência de isolamento de domínio sobre a máquina de estados (anti-enumeração)

- **Decision**: Tanto em `AtendimentoService.concluir(Long id, ConcluirAtendimentoRequest request)` quanto em `AtendimentoService.cancelar(Long id)`, executar **primeiro** a busca filtrada por posse via `atendimentoRepository.findWithDetalhesByIdAndUsuarioId(id, usuarioId)` combinada com `domainOwnershipGuard.requireOwned(..., RESOURCE_NAME)` e **somente depois** invocar `atendimento.concluir(...)` ou `atendimento.cancelar()`.
- **Rationale**:
  - Se a Profissional A tentar concluir ou cancelar um atendimento da Profissional B que já está `CONCLUIDO` ou `CANCELADO`, ela recebe `404 Not Found` idêntico ao de um ID inexistente — nunca `409 Conflict`, o que impediria enumeração tanto da existência quanto do estado de registros alheios.
  - Reaproveita a query `findWithDetalhesByIdAndUsuarioId` já pronta no `AtendimentoRepository`, hidratando `cliente`, `itens` e `itens.servico` em uma única consulta sob `spring.jpa.open-in-view=false`, viabilizando `AtendimentoResponse.from(salvo)` sem `LazyInitializationException`.
- **Alternatives considered**:
  - Buscar por `findById(id)`, checar status e depois checar proprietária: vazaria o status de atendimentos alheios via `409` vs `404`. Descartado por violar segurança/anti-enumeração.
  - Usar `findByIdAndUsuarioId(id, usuarioId)` sem `JOIN FETCH`: falharia ao serializar `cliente`/`itens`/`servico` no `AtendimentoResponse.from(...)` devido a `open-in-view=false`. Descartado.

---

## R5 — Contrato opcional de `anotacoesTecnicas` em `PATCH /atendimentos/{id}/concluir`

- **Decision**: Definir o record `ConcluirAtendimentoRequest(String anotacoesTecnicas)` em `agenda/dto/` e recebê-lo no controller como `@RequestBody(required = false) @Valid ConcluirAtendimentoRequest request`.
  - Requisição sem corpo (`request == null`), `{}` (`anotacoesTecnicas == null`) ou `{ "anotacoesTecnicas": "   " }` concluem normalmente com `anotacoesTecnicas` normalizado para `null`.
  - Requisição com `{ "anotacoesTecnicas": "  Retoque raiz 7.1 + OX 20vol  " }` grava `"Retoque raiz 7.1 + OX 20vol"` (texto `trim()`).
  - Não impor `@Size` arbitrário além do tipo `TEXT` já existente na coluna `atendimento.anotacoes_tecnicas` (alinhado ao padrão de `ClienteRequest.observacoesGerais`).
- **Rationale**:
  - Atende diretamente ao requisito funcional de envio opcional de `anotacoes_tecnicas` no ato da conclusão e mantém o contrato compatível com `[S3-04]` (ficha técnica).
  - Evita que clientes enviando string em branco poluam o histórico técnico cronológico com espaços.
- **Alternatives considered**:
  - Tornar `@RequestBody` obrigatório (`required = true`): quebraria clientes HTTP que chamam `PATCH /atendimentos/{id}/concluir` sem corpo. Descartado.
  - Usar `Map<String, Object>`: perderia tipagem forte, validação Jackson e documentação OpenAPI. Descartado.

---

## R6 — Transacionalidade e preservação integral de histórico

- **Decision**: Anotar `AtendimentoService.concluir` e `AtendimentoService.cancelar` com `@Transactional` (read-write) e persistir via `atendimentoRepository.save(atendimento)` apenas após sucesso da validação de posse e da máquina de estados. Não chamar `recalcularValorTotal()`, não alterar `itens`/`precoPraticado`/`valorTotal`/`dataHora`/`cliente` e não revalidar `ativo=true` de `cliente` ou `servico`.
- **Rationale**:
  - Garante atomicidade na gravação de `status` e `anotacoesTecnicas` em uma única transação.
  - Preserva 100% da fotografia financeira (`precoPraticado` e `valorTotal`) consolidada em `[S3-02]`, mesmo após reajuste ou inativação lógica posterior de cliente ou serviços no catálogo.
- **Alternatives considered**:
  - Executar `UPDATE` JPQL direto (`@Modifying`): pularia a validação da máquina de estados no agregado, exigiria segunda consulta para montar o `AtendimentoResponse` e poderia causar dessincronização no persistence context. Descartado.

---

## R7 — Schema, Flyway e Segurança

- **Decision**: Não criar nova migration Flyway nem alterar `SecurityConfig.java`.
- **Rationale**:
  - `V1__criar_tabelas_iniciais.sql` já define `atendimento.status VARCHAR(50) NOT NULL DEFAULT 'AGENDADO' CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO'))` e `atendimento.anotacoes_tecnicas TEXT`.
  - `SecurityConfig.java` já libera o método `PATCH` na configuração de CORS e protege `anyRequest().authenticated()` com `JwtAuthenticationFilter` stateless (`401` em ausência/invalidez de token).
- **Alternatives considered**:
  - Adicionar colunas de auditoria (`concluido_em`, `cancelado_em`): não foram solicitadas no escopo de `[S3-03]` nem previstas no `V1`/Constitution. Descartado para manter pragmatismo de MVP.

---

## R8 — Estratégia de testes espelhados no módulo `agenda`

- **Decision**: Criar três novas classes de teste em `src/test/java/com/br/lfp/jujubas/agenda/` espelhando os pacotes de produção (`entity`, `service`, `controller`), utilizando apenas as dependências já presentes no `pom.xml` (JUnit 5, Mockito, `@WebMvcTest`, `TestJwtSupport`), mantendo todas as suítes `[S3-01]` e `[S3-02]` inalteradas e verdes:
  1. `agenda/entity/AtendimentoStatusTransitionDomainTest`: matriz completa de `StatusAtendimento.podeTransitarPara`, `Atendimento.concluir` (com texto, com espaços, nulo, em branco), `Atendimento.cancelar`, todas as transições inválidas lançando `InvalidAtendimentoStatusTransitionException` e preservação de `itens`/`precoPraticado`/`valorTotal`.
  2. `agenda/service/AtendimentoStatusTransitionServiceTest`: conclusão (com/sem anotações, cliente/serviço inativos e reajustados), cancelamento, todas as transições inválidas (verificando que `save` nunca é chamado), atendimento inexistente e acesso cruzado contra atendimentos alheios (`AGENDADO`, `CONCLUIDO` e `CANCELADO` → sempre `DomainResourceNotFoundException` antes da máquina de estados), verificação de `@Transactional` não `readOnly`.
  3. `agenda/controller/AtendimentoStatusTransitionContractTest`: `PATCH /atendimentos/{id}/concluir` (sem corpo, `{}`, com `anotacoesTecnicas`, com JSON malformado `400`), `PATCH /atendimentos/{id}/cancelar`, `200 OK` com DTO completo preservando itens/valores, `409 Conflict` com `ApiErrorResponse` nas transições inválidas, `404 Not Found` para inexistente/alheio, `400 Bad Request` para `{id}` inválido e `401 Unauthorized` sem JWT/token inválido/expirado.
- **Rationale**:
  - Segue exatamente o padrão já consolidado em `[S3-02]` (`entity/`, `service/`, `controller/`), sem adicionar H2 ou Testcontainers (Custo Zero e rapidez de execução).
  - Cobre unitariamente a máquina de estados, a orquestração/isolamento no serviço e o contrato HTTP/segurança/erros na camada web.
- **Alternatives considered**:
  - Subir Testcontainers PostgreSQL ou H2: adicionaria nova dependência não presente no `pom.xml` e exigiria Docker no ambiente de desenvolvimento Windows. Descartado (pode ser tratado em suíte E2E dedicada se necessário).
