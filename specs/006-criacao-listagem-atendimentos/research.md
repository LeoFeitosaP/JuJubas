# Pesquisa Técnica e Decisões de Arquitetura: Criação e Listagem de Atendimentos na Agenda com Isolamento de Domínio

**Feature**: `006-criacao-listagem-atendimentos` | **Card**: `[S3-01]` | **Data**: 2026-12-21  
**Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas da Phase 0 para implementar a base do módulo `agenda` (`POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}`) no backend do **Software da Juju**, respeitando a [constitution.md](../../.specify/memory/constitution.md), o esquema `V1__criar_tabelas_iniciais.sql` e o contrato modular de isolamento definido em [domain-isolation-contract.md](../002-autenticacao-jwt-isolamento/contracts/domain-isolation-contract.md).

---

## 1. Aproveitamento Integral do Esquema `V1__criar_tabelas_iniciais.sql` sem Nova Migration Flyway

- **Decision**: Não criar nova migration Flyway nem alterar as entidades já estabilizadas `Atendimento.java`, `ItemAtendimento.java` ou `StatusAtendimento.java`. As tabelas `atendimento` (com `status VARCHAR(50) NOT NULL DEFAULT 'AGENDADO'`, `valor_total NUMERIC(10, 2) NOT NULL DEFAULT 0.00`, `anotacoes_tecnicas TEXT`, FKs para `usuario` e `cliente`, `CHECK` de status e índice `idx_atendimento_usuario`) e `item_atendimento` (`preco_praticado NUMERIC(10, 2) NOT NULL`, `ON DELETE CASCADE` em `atendimento_id` e FK para `servico`) já existem na `V1` e passam integralmente em `spring.jpa.hibernate.ddl-auto=validate`. A entidade `Atendimento` já possui `@OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)`, o método `adicionarItem(ItemAtendimento)` e `@PrePersist` garantindo fallback de `status = AGENDADO` e `valorTotal = 0.00`.
- **Rationale**:
  - Diferentemente de `cliente` (`V2`) e `servico` (`V3`), cujo ciclo de vida adota exclusão lógica por coluna `ativo`, `Atendimento` possui máquina de estados própria via `StatusAtendimento` (`AGENDADO`, `CONCLUIDO`, `CANCELADO`), conforme previsto na Constituição do projeto.
  - Reaproveitar integralmente as tabelas e entidades existentes mantém 100% da entrega encapsulada no módulo `agenda` (sem tocar em migrations, `auth`, `cliente`, `catalogo` ou `financeiro`).
- **Alternatives considered**:
  - *Criar migration `V4` adicionando coluna `ativo` em `atendimento`*: rejeitada por duplicar e conflitar com a semântica constitucional de `StatusAtendimento.CANCELADO`.
  - *Adicionar índice composto em `V4` antecipadamente*: rejeitada por pragmatismo de MVP — o índice `idx_atendimento_usuario` já atende ao recorte por cabeleireira até 5.000 atendimentos por profissional, e otimizações de índice por `(usuario_id, data_hora)` podem ser introduzidas posteriormente apenas se métricas reais exigirem.

---

## 2. Consultas JPQL Escopadas com `JOIN FETCH` e Intervalo Semiaberto `[início, fimExclusivo)` no PostgreSQL

- **Decision**: Preservar integralmente os quatro métodos existentes em `AtendimentoRepository` (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`), utilizados em `MultiTenantDomainIsolationTest`, e adicionar três consultas JPQL explícitas filtradas obrigatoriamente por `a.usuario.id = :usuarioId` com `JOIN FETCH a.cliente LEFT JOIN FETCH a.itens i LEFT JOIN FETCH i.servico`:
  1. `findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(@Param("usuarioId") Long usuarioId)` — `ORDER BY a.dataHora ASC, a.id ASC, i.id ASC` (listagem geral sem filtros).
  2. `findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(@Param("usuarioId") Long usuarioId, @Param("inicioInclusivo") LocalDateTime inicioInclusivo, @Param("fimExclusivo") LocalDateTime fimExclusivo)` — `WHERE a.usuario.id = :usuarioId AND a.dataHora >= :inicioInclusivo AND a.dataHora < :fimExclusivo ORDER BY a.dataHora ASC, a.id ASC, i.id ASC` (listagem diária ou por faixa de datas).
  3. `findWithDetalhesByIdAndUsuarioId(@Param("id") Long id, @Param("usuarioId") Long usuarioId)` — `WHERE a.id = :id AND a.usuario.id = :usuarioId ORDER BY i.id ASC` (detalhamento unitário).
- **Rationale**:
  - `backend/src/main/resources/application.properties` configura `spring.jpa.open-in-view=false`; o `JOIN FETCH` carrega `cliente`, `itens` e `servico` na mesma consulta dentro de `@Transactional(readOnly = true)`, evitando `LazyInitializationException` e o problema de N+1 queries.
  - No Hibernate 6+ (Spring Boot `4.2.0`), a desduplicação das instâncias raiz em `JOIN FETCH` de coleção ocorre automaticamente em memória sem exigir `SELECT DISTINCT` (que conflitaria no PostgreSQL caso combinado com colunas de ordenação adicionais).
  - As consultas **não** filtram por `cliente.ativo = true` nem `servico.ativo = true`, preservando integralmente a leitura de atendimentos históricos mesmo quando a cliente ou algum serviço vinculado tiver sido inativado logicamente após o agendamento (`FR-010`, `SC-006`).
  - Utilizar o intervalo semiaberto `>= inicio.atStartOfDay() AND < fim.plusDays(1).atStartOfDay()` elimina o bug clássico de arredondamento de `LocalTime.MAX` (`23:59:59.999999999`) para `00:00:00.000000` do dia seguinte em colunas `TIMESTAMP` (precisão de microssegundos) no PostgreSQL.
- **Alternatives considered**:
  - *`BETWEEN :inicio AND :fim` com `fim.atTime(LocalTime.MAX)`*: rejeitada pelo risco de arredondamento de nanossegundos na meia-noite seguinte no PostgreSQL, que incluiria indevidamente atendimentos de `00:00:00` do dia posterior.
  - *Carregamento `LAZY` sem `JOIN FETCH`*: rejeitada por causar múltiplas queries (N+1) ao montar `AtendimentoResponse` e falhar fora de sessão JPA com `open-in-view=false`.
  - *Consulta única com `:inicio IS NULL OR ...`*: rejeitada por problemas conhecidos de inferência de tipo JDBC no PostgreSQL ao passar parâmetros temporais nulos.

---

## 3. Contrato de DTOs (`record`, `camelCase`) Preparado para as Evoluções da Semana 3 (`[S3-02]`, `[S3-03]`, `[S3-04]`)

- **Decision**: Criar Java `record` DTOs dedicados em `com.br.lfp.jujubas.agenda.dto`, seguindo a convenção `camelCase` adotada pelos módulos `auth`, `cliente` e `catalogo`:
  - `AtendimentoRequest`: `@NotNull Long clienteId`, `@NotNull LocalDateTime dataHora`, `@NotEmpty List<@NotNull @Valid ItemAtendimentoRequest> servicos`.
  - `ItemAtendimentoRequest`: `@NotNull Long servicoId`.
  - `AtendimentoResponse`: `Long id`, `LocalDateTime dataHora`, `StatusAtendimento status`, `BigDecimal valorTotal`, `String anotacoesTecnicas`, `ClienteResumoResponse cliente`, `List<ItemAtendimentoResponse> itens`, com fábrica `from(Atendimento)`.
  - `ClienteResumoResponse`: `Long id`, `String nome`, `String telefone`, com fábrica `from(Cliente)`.
  - `ItemAtendimentoResponse`: `Long id`, `Long servicoId`, `String categoria`, `String nomeVariacao`, `BigDecimal precoPraticado`, com fábrica `from(ItemAtendimento)`.
  - Manter o comportamento padrão do Jackson 3 no Spring Boot (`FAIL_ON_UNKNOWN_PROPERTIES = false`), garantindo que quaisquer campos extras enviados no JSON (como `usuarioId` ou `status`) sejam ignorados silenciosamente; a proprietária é resolvida exclusivamente via `AuthenticatedUserProvider.getCurrentUserReference()` e o status inicial é sempre forçado para `StatusAtendimento.AGENDADO`.
- **Rationale**:
  - Modelar cada entrada da lista `servicos` como `ItemAtendimentoRequest` (`{ "servicoId": 10 }`) permite adicionar `BigDecimal precoPraticado` opcional no card `[S3-02]` sem quebrar o contrato JSON com o frontend.
  - Expor `status`, `valorTotal` e `anotacoesTecnicas` em `AtendimentoResponse` deixa o contrato pronto para `[S3-02]` (preservação/ajuste de preços), `[S3-03]` (transições `CONCLUIDO`/`CANCELADO`) e `[S3-04]` (ficha técnica), sem nunca expor entidades JPA nem `usuarioId`.
- **Alternatives considered**:
  - *`List<Long> servicos`*: rejeitada por exigir quebra de contrato JSON ao evoluir para preço praticado ajustável por item em `[S3-02]`.
  - *Propriedades JSON em `snake_case`*: rejeitada por quebrar a consistência do contrato já estabelecido em `auth`, `cliente` e `catalogo`.

---

## 4. Validação Transacional Cruzada (`cliente` e `catalogo`), Atomicidade e Inicialização Monetária

- **Decision**: Em `AtendimentoService.criar(AtendimentoRequest)` (`@Transactional`):
  1. Resolver `Long usuarioId = authenticatedUserProvider.getCurrentUserId()` e `Usuario proprietaria = authenticatedUserProvider.getCurrentUserReference()`.
  2. Validar e obter a cliente via `domainOwnershipGuard.requireOwned(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(request.clienteId(), usuarioId), "Cliente")`.
  3. Validar e resolver todos os serviços em `request.servicos()` via `domainOwnershipGuard.requireOwned(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(item.servicoId(), usuarioId), "Serviço")`, utilizando um `Map<Long, Servico>` local à requisição para evitar consultas repetidas quando o mesmo `servicoId` aparecer mais de uma vez na mesma lista.
  4. Criar `Atendimento` com `status = StatusAtendimento.AGENDADO`, `valorTotal = new BigDecimal("0.00")`. Para cada item solicitado, copiar `servico.getPrecoPadrao().setScale(2, RoundingMode.UNNECESSARY)` para `ItemAtendimento.precoPraticado`, vincular via `atendimento.adicionarItem(itemAtendimento)` e somar ao acumulador `valorTotal` (`BigDecimal` escala 2).
  5. Persistir atomicamente via `atendimentoRepository.save(atendimento)` e retornar `AtendimentoResponse.from(salvo)`.
- **Rationale**:
  - Reutiliza diretamente os métodos `findByIdAndUsuarioIdAndAtivoTrue` já existentes em `ClienteRepository` e `ServicoRepository` sem alterar os pacotes `cliente`, `catalogo` ou `auth`.
  - Garante atomicidade total: se a cliente ou qualquer serviço da lista (mesmo misturado com serviços válidos próprios) não existir, estiver inativo ou pertencer a outra profissional, `DomainResourceNotFoundException` (`404 Not Found` anti-enumeração) é lançada antes de qualquer `save`.
  - Garante precisão monetária absoluta (`BigDecimal`, escala 2, sem arredondamento silencioso), respeitando integralmente a Constituição do projeto.
- **Alternatives considered**:
  - *Permitir agendar novos atendimentos para clientes ou serviços inativados*: rejeitada porque contradiz a exclusão lógica de `[S2-02]`/`[S2-03]` e as regras `FR-004`/`FR-005` da especificação.
  - *Retornar `403 Forbidden` quando o `clienteId` ou `servicoId` pertence a outra cabeleireira*: rejeitada por violar a política anti-enumeração (`404 Not Found`) estabelecida em `[S2-01]`, `[S2-02]` e `[S2-03]`.

---

## 5. Semântica e Validação de Filtros em `GET /atendimentos` (`data` vs `inicio`/`fim`)

- **Decision**: Expor três parâmetros de query opcionais em `GET /atendimentos`, todos anotados com `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)` (`LocalDate`):
  - `data` (opcional) — filtro de dia inteiro (`YYYY-MM-DD`, visão diária da Agenda).
  - `inicio` (opcional) — data inicial inclusiva (`YYYY-MM-DD`, visão semanal ou por período).
  - `fim` (opcional) — data final inclusiva (`YYYY-MM-DD`, visão semanal ou por período).
  No `AtendimentoService.listar(LocalDate data, LocalDate inicio, LocalDate fim)`:
  - Se `data != null && (inicio != null || fim != null)` → lançar `InvalidAgendaFilterException("Não é permitido combinar o filtro 'data' com 'inicio'/'fim'.")`.
  - Se `(inicio != null) != (fim != null)` → lançar `InvalidAgendaFilterException("Informe ambos os parâmetros 'inicio' e 'fim' para filtrar por período.")`.
  - Se `inicio != null && inicio.isAfter(fim)` → lançar `InvalidAgendaFilterException("A data de 'inicio' não pode ser posterior à data de 'fim'.")`.
  - Se `data != null` → consultar `[data.atStartOfDay(), data.plusDays(1).atStartOfDay())`.
  - Se `inicio != null && fim != null` → consultar `[inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay())` (válido inclusive quando `inicio.equals(fim)`).
  - Caso nenhum filtro seja informado → consultar `findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(usuarioId)`.
- **Rationale**:
  - Atende com clareza à visão diária e à visão semanal/por faixa de datas no frontend, gerando contrato OpenAPI limpo (`type: string, format: date`).
  - Garante HTTP `400 Bad Request` padronizado (`ApiErrorResponse`) tanto para formatos de data inválidos (`MethodArgumentTypeMismatchException`) quanto para combinações ou intervalos inconsistentes (`InvalidAgendaFilterException`).
- **Alternatives considered**:
  - *Ignorar silenciosamente filtros conflitantes ou intervalos incompletos*: rejeitada por violar `FR-009` e mascarar erros de integração do cliente HTTP.
  - *Exigir `LocalDateTime` nos parâmetros `inicio`/`fim`*: rejeitada por dificultar a navegação diária/semanal do calendário e exigir que o cliente monte `00:00:00`/`23:59:59` manualmente; usar `LocalDate` com intervalo semiaberto no servidor evita erros de fuso/arredondamento.

---

## 6. Tratamento de Exceções Escopado ao Módulo `agenda` e Estratégia de Testes Automatizados

- **Decision**:
  - Criar `InvalidAgendaFilterException` (exceção de domínio não verificada) e `AtendimentoExceptionHandler` (`@RestControllerAdvice(assignableTypes = AtendimentoController.class)`, `@Order(Ordered.HIGHEST_PRECEDENCE)`) em `com.br.lfp.jujubas.agenda.exception`, mapeando `InvalidAgendaFilterException` e `MethodArgumentTypeMismatchException` para HTTP `400 Bad Request` com `ApiErrorResponse`, sem alterar `GlobalSecurityExceptionHandler` em `auth/`.
  - Manter `backend/pom.xml` inalterado e criar três classes de teste espelhando os pacotes do módulo em `backend/src/test/java/com/br/lfp/jujubas/agenda/`:
    1. `AtendimentoServiceTest`: testes unitários (JUnit 5 + Mockito) cobrindo criação (1 e múltiplos serviços, serviço repetido, `status = AGENDADO`, cópia de `precoPadrao` e soma exata em `valorTotal`, atomicidade quando cliente ou qualquer serviço falha), listagem (geral, por `data`, por `inicio`/`fim`, `inicio == fim`, e todas as rejeições de filtro inválido), detalhamento (incluindo leitura histórica) e `DomainResourceNotFoundException` em acessos inexistentes/cruzados.
    2. `AtendimentoControllerSecurityAndIsolationTest`: testes `@WebMvcTest(controllers = AtendimentoController.class)` importando `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `AtendimentoService` e `AtendimentoExceptionHandler`, usando tokens JWT reais (`TestJwtSupport`) para **Cabeleireira A** e **Cabeleireira B**. Valida `401` sem token/token inválido/expirado, `201 Created` (ignorando `usuarioId` e `status` arbitrários no JSON), listagem filtrada por `data` e `inicio`/`fim`, detalhamento `GET /atendimentos/{id}` e isolamento estrito multi-cabeleireira (`404` anti-enumeração ao agendar com cliente/serviço alheio ou consultar atendimento alheio).
    3. `AtendimentoContractAndErrorHandlingTest`: valida contratos JSON `camelCase`, não exposição de entidades JPA nem `usuarioId`, ausência de `500 Internal Server Error`, e estrutura padronizada `ApiErrorResponse`/`fieldErrors` em falhas de Bean Validation (`400`), JSON malformado (`400`), datas/IDs inválidos (`400`), intervalo inconsistente/conflitante (`400`), ausência de token (`401`) e recurso não encontrado (`404`).
- **Rationale**:
  - Espelha exatamente o padrão consolidado nos módulos `cliente` e `catalogo` (`ClienteExceptionHandler`, `ServicoExceptionHandler`, `*ServiceTest`, `*ControllerSecurityAndIsolationTest` e `*ContractAndErrorHandlingTest`).
  - Executa rapidamente com `.\mvnw.cmd test` sem exigir PostgreSQL ou Docker ativos, enquanto a validação real contra PostgreSQL + Flyway (`V1`..`V3`) + `ddl-auto=validate` fica documentada no [quickstart.md](./quickstart.md).
- **Alternatives considered**:
  - *Alterar `GlobalSecurityExceptionHandler` em `auth/`*: rejeitada para manter a entrega estritamente encapsulada no módulo `agenda`.
  - *Adicionar Testcontainers ou H2 no `pom.xml`*: rejeitada por introduzir dependências não previstas no projeto e, no caso de H2, divergir de semânticas nativas do PostgreSQL (`TIMESTAMP`, `BOOLEAN`, Flyway).
