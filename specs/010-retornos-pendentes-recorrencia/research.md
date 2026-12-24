# Phase 0 Research: Consulta de Retornos Pendentes (Alertas de Recorrência)

**Feature**: `010-retornos-pendentes-recorrencia` | **Card**: `[S4-01]` | **Data**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas que resolvem todas as escolhas de arquitetura, contrato, consulta e testes para o endpoint de Retornos Pendentes no backend do Software da Juju. Não restam itens `NEEDS CLARIFICATION`.

---

## R1 — Rota do Endpoint e Alocação do Controller

- **Decision**: Expor **`GET /retornos-pendentes`** por meio de um novo controller dedicado `RetornoPendenteController` dentro de `com.br.lfp.jujubas.agenda.controller` (`@RequestMapping("/retornos-pendentes")`, `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`), e registrar `RetornoPendenteController.class` no atributo `assignableTypes` de `AtendimentoExceptionHandler` (junto a `AtendimentoController.class` e `ClienteHistoricoController.class`).
- **Rationale**:
  - Rota de nível raiz para alerta do Dashboard evita qualquer conflito ou ambiguidade com `GET /clientes/{id}` (`ClienteController`) e `GET /atendimentos/{id}` (`AtendimentoController`).
  - Alinha-se à convenção principal solicitada para o card `[S4-01]` e prepara um espaço semântico natural para os próximos alertas do Dashboard na Semana 4 (ex.: aniversariantes e resumo financeiro).
  - Não exige nenhuma alteração em `SecurityConfig`: `anyRequest().authenticated()` já exige JWT válido e o CORS já libera o método `GET`.
  - Mantém o grafo de dependências entre módulos estritamente acíclico (`agenda -> {auth, cliente, catalogo}`; zero imports de `cliente` para `agenda`).
- **Alternatives considered**:
  - `GET /clientes/retornos-pendentes`: risco de sobreposição semântica com `/{id}` em `ClienteController` e mistura alertas operacionais de Dashboard no recurso CRUD de clientes.
  - `GET /agenda/retornos-pendentes`: não existe prefixo `/agenda` em nenhum endpoint atual da API (o módulo expõe `/atendimentos`).

---

## R2 — Service Dedicado e Relógio Determinístico (`Clock`)

- **Decision**: Criar `RetornoPendenteService` em `com.br.lfp.jujubas.agenda.service` (`@Service`, `@Transactional(readOnly = true)` em `listarRetornosPendentes()`), injetando `AtendimentoRepository` e `AuthenticatedUserProvider` via construtor público anotado com `@Autowired` que delega para um construtor package-private recebendo `java.time.Clock` (padrão `Clock.systemDefaultZone()`).
- **Rationale**:
  - Mantém `AtendimentoService` (201 linhas) focado no ciclo de vida, itens e ficha técnica de atendimentos, dando alta coesão à regra de elegibilidade e consolidação de recorrência.
  - Permite testes unitários 100% determinísticos com `Clock.fixed(...)` para validar fronteiras de data (vencimento hoje com `0` dias de atraso, vencimento amanhã excluído, agendamento no início do dia corrente), sem introduzir bean global de `Clock` nem alterar `JujubasApplication` ou slices `@WebMvcTest` existentes.
- **Alternatives considered**:
  - Adicionar o método diretamente em `AtendimentoService`: aumentaria acoplamento e tamanho da classe sem ganho de reuso.
  - Chamar `LocalDate.now()` diretamente sem `Clock`: dificultaria testes determinísticos de virada de dia e deixaria testes frágeis dependentes da data do servidor.
  - Declarar `@Bean Clock` global: desnecessário no MVP e obrigaria alterar slices de teste existentes.

---

## R3 — Contrato do DTO de Saída (`RetornoPendenteResponse`)

- **Decision**: Criar o record Java plano `RetornoPendenteResponse` em `com.br.lfp.jujubas.agenda.dto` com os campos:
  `clienteId` (`Long`), `nome` (`String`), `telefone` (`String`), `servicoId` (`Long`), `categoria` (`String`), `nomeVariacao` (`String`), `diasRecorrencia` (`Integer`), `dataUltimoAtendimento` (`LocalDate`), `dataPrevistaRetorno` (`LocalDate`) e `diasEmAtraso` (`Long`).
- **Rationale**:
  - Segue rigorosamente a convenção camelCase de JSON já praticada em `AtendimentoResponse`, `ItemAtendimentoResponse`, `ClienteResponse` e `ServicoResponse`.
  - Entrega em estrutura achatada todos os dados necessários para renderização do cartão no Dashboard, ordenação e montagem do link `wa.me` no frontend (preservando o `telefone` cadastrado da cliente).
  - Nunca expõe entidades JPA nem dados da conta proprietária (`Usuario`).
- **Alternatives considered**:
  - Reutilizar `ClienteResumoResponse` e objetos aninhados: aumentaria o aninhamento sem necessidade para um cartão plano de leitura do Dashboard.
  - Usar `snake_case` nos nomes de propriedades JSON: quebraria a consistência com os demais endpoints do backend.

---

## R4 — Query JPQL Consolidada Anti-`N+1` e Consolidação Determinística em Memória

- **Decision**: Criar o record de projeção `RetornoPendenteCandidato` em `com.br.lfp.jujubas.agenda.repository` e adicionar uma única query JPQL em `AtendimentoRepository` com projeção por construtor (`SELECT new ...RetornoPendenteCandidato(...)`), `JOIN` em `a.cliente`, `a.itens` e `i.servico`, filtros explícitos de posse em todas as entidades (`a.usuario.id = :usuarioId`, `c.usuario.id = :usuarioId`, `s.usuario.id = :usuarioId`), `c.ativo = true`, `a.status = :statusConcluido`, `s.diasRecorrencia IS NOT NULL AND s.diasRecorrencia > 0`, subconsulta `NOT EXISTS` para agendamentos futuros (`futuro.usuario.id = :usuarioId`, `futuro.cliente.id = c.id`, `futuro.status = :statusAgendado`, `futuro.dataHora >= :inicioDeHoje`), e ordenação `ORDER BY a.dataHora DESC, a.id DESC`. Executar a deduplicação, o cálculo de datas/atraso, a consolidação por cliente e a ordenação final em `RetornoPendenteService`:
  1. Deduplicar por `(clienteId, servicoId)` mantendo apenas a conclusão mais recente (`dataHora DESC, atendimentoId DESC`).
  2. Calcular `dataUltimoAtendimento = dataHora.toLocalDate()`, `dataPrevistaRetorno = dataUltimoAtendimento.plusDays(diasRecorrencia)`, filtrar `!dataPrevistaRetorno.isAfter(hoje)` (`<= hoje`) e calcular `diasEmAtraso = ChronoUnit.DAYS.between(dataPrevistaRetorno, hoje)` (`>= 0`).
  3. Consolidar no máximo 1 alerta por `clienteId`, selecionando o serviço mais urgente: `dataPrevistaRetorno ASC` (maior atraso), depois `dataUltimoAtendimento DESC`, depois `servicoId ASC`.
  4. Ordenar a lista final por `diasEmAtraso DESC`, depois `nome` case-insensitive ASC (com fallback natural), depois `clienteId ASC`.
- **Rationale**:
  - Executa **uma única consulta SQL** (zero `N+1`), é 100% compatível com `spring.jpa.open-in-view=false` e evita as armadilhas de `JOIN FETCH` com filtragem parcial em coleções no Hibernate.
  - Mantém JPQL 100% portável (sem aritmética de intervalo de datas específica do PostgreSQL).
  - Garante defesa em profundidade (`usuario.id = :usuarioId` em `a`, `c`, `s` e `futuro`).
  - Exclui clientes inativadas logicamente (`c.ativo = true`), preserva histórico de serviços recorrentes eventualmente inativados no catálogo (`s.ativo` não é filtrado) e ignora agendamentos antigos abandonados no passado (`futuro.dataHora >= :inicioDeHoje`).
- **Alternatives considered**:
  - `JOIN FETCH` de `Atendimento` + `itens` + `servico` filtrando em Java: traria dados desnecessários (inclusive serviços sem recorrência, clientes inativadas e clientes com agendamento futuro) e colunas desnecessárias (`anotacoes_tecnicas TEXT`).
  - Native query com `INTERVAL` do PostgreSQL: acopla o repositório a SQL específico do dialeto e dificulta evolução/portabilidade sem ganho relevante para o volume de MVP.
  - Múltiplas consultas por cliente ou serviço: introduziria `N+1` e degradaria o tempo de resposta abaixo da meta `< 1 s`.

---

## R5 — Zero Novas Dependências e Zero Migrations Flyway

- **Decision**: Não alterar `backend/pom.xml` e não criar nova migration Flyway.
- **Rationale**: As migrations existentes (`V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql`, `V3__adicionar_ativo_servico.sql`) já disponibilizam todas as colunas necessárias (`atendimento.usuario_id`, `atendimento.cliente_id`, `atendimento.data_hora`, `atendimento.status`, `item_atendimento.atendimento_id`, `item_atendimento.servico_id`, `servico.dias_recorrencia`, `cliente.ativo`) e os índices de `usuario_id`. `spring.jpa.hibernate.ddl-auto=validate` permanece inalterado.
- **Alternatives considered**: Criar índices compostos prematuros via `V4`: desnecessário para o volume atual do MVP; pode ser adicionado posteriormente caso métricas reais de produção indiquem necessidade.

---

## R6 — Atualização da Collection Postman

- **Decision**: Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` (metadados `info.name` e `info.description`) e adicionar a pasta **`08 - Retornos Pendentes (Alertas de Recorrência)`**, reutilizando exclusivamente as variáveis existentes (`{{baseUrl}}`, `{{tokenA}}` / `{{token}}`, `{{tokenB}}`) sem credenciais hardcoded, cobrindo:
  - Cenário de sucesso autenticado como Cabeleireira A (`200 OK`, validando contrato DTO, ordenação e exclusões — usando datas dinâmicas em pre-request script quando aplicável).
  - Cenário de isolamento autenticado como Cabeleireira B (`200 OK`, garantindo ausência de clientes da Cabeleireira A).
  - Cenário sem header `Authorization` (`401 Unauthorized` + `ApiErrorResponse`).
  - Cenário com token Bearer inválido (`401 Unauthorized` + `ApiErrorResponse`).
- **Rationale**: Mantém o padrão adotado nas Semanas 2 e 3 (`01` a `07`) e atende integralmente aos critérios de validação manual do card `[S4-01]`.
- **Alternatives considered**: Criar um arquivo de collection separado: fragmentaria o fluxo de validação ponta a ponta já consolidado na collection principal.

---

## R7 — Estratégia de Testes Automatizados Espelhados

- **Decision**: Adicionar três suítes espelhando exatamente os pacotes alterados em `backend/src/test/java/com/br/lfp/jujubas/agenda/`:
  1. `repository/RetornoPendenteQueryContractTest.java`: validação estrutural da anotação `@Query` (projeção `RetornoPendenteCandidato`, os 4 filtros `usuarioId`, `c.ativo = true`, `a.status = :statusConcluido`, `s.diasRecorrencia IS NOT NULL`, `s.diasRecorrencia > 0`, `NOT EXISTS` com `futuro.status = :statusAgendado` e `futuro.dataHora >= :inicioDeHoje`, `ORDER BY a.dataHora DESC, a.id DESC`).
  2. `service/RetornoPendenteServiceTest.java`: testes unitários determinísticos com `Clock.fixed(...)` validando `@Transactional(readOnly = true)`, cálculo de `dataPrevistaRetorno` e `diasEmAtraso`, fronteira vencendo hoje (`0`), exclusão de vencimento futuro (`> hoje`), sobrescrita por conclusão mais recente do mesmo serviço, consolidação de múltiplos serviços recorrentes da mesma cliente com desempate determinístico, ordenação final entre clientes com desempate, lista vazia e uso de `AuthenticatedUserProvider`.
  3. `controller/RetornoPendenteContractTest.java`: `@WebMvcTest(RetornoPendenteController.class)` com `SecurityConfig` e `JwtService` reais testando `200 OK` populado e vazio (`[]`), contrato JSON completo do DTO (sem vazamento de entidades), isolamento multi-tenant entre Cabeleireira A e B e bloqueio `401 Unauthorized` (token ausente, malformado, adulterado e expirado) com zero interações com o repositório.
- **Rationale**: Replica fielmente o padrão consagrado em `009-ficha-tecnica-historico-cliente` (`repository`, `service`, `controller`), garantindo cobertura rápida, determinística e sem dependência de banco externo para rodar `.\mvnw.cmd test`.
- **Alternatives considered**: Testes que dependem de instância PostgreSQL externa no Maven build: quebrariam execução local offline/CI sem container.
