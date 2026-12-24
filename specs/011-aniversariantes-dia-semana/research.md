# Phase 0 Research: Consulta de Aniversariantes do Dia e da Semana

**Feature**: `011-aniversariantes-dia-semana` | **Card**: `[S4-02]` | **Data**: `2026-12-24` | **Spec**: [spec.md](./spec.md)

Este documento consolida as decisões técnicas que resolvem todas as escolhas de arquitetura, contrato, validação, consulta e testes para o endpoint de Aniversariantes no backend do Software da Juju. Não restam itens `NEEDS CLARIFICATION`.

---

## R1 — Rota do Endpoint e Alocação de Controller Dedicado no Módulo `cliente`

- **Decision**: Expor **`GET /clientes/aniversariantes`** por meio de um novo controller dedicado `AniversarianteController` em `com.br.lfp.jujubas.cliente.controller` (`@RequestMapping("/clientes/aniversariantes")`, `@Tag(name = "Clientes", ...)`, `@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)`). Atualizar `ClienteExceptionHandler` para incluir `AniversarianteController.class` em `assignableTypes` (junto a `ClienteController.class`) e mapear `InvalidAniversariantePeriodoException` para HTTP `400 Bad Request` (`ApiErrorResponse`).
- **Rationale**:
  - No Spring MVC com `PathPatternParser`, o segmento estático `/clientes/aniversariantes` tem precedência determinística sobre o template `/clientes/{id}` em `ClienteController`, sem risco de conflito ou conversão de `"aniversariantes"` para `Long`.
  - Manter o endpoint em controller próprio preserva `ClienteController` focado no CRUD e evita quebrar os slices `@WebMvcTest(controllers = ClienteController.class)` existentes (`ClienteControllerSecurityAndIsolationTest`, `ClienteContractAndErrorHandlingTest`).
  - Concentra 100% dos artefatos desta entrega dentro do módulo `cliente` (conforme exigido pelo card `[S4-02]`), mantendo o grafo de dependências acíclico (`cliente -> auth` apenas).
  - Não exige alteração em `SecurityConfig`: `anyRequest().authenticated()` já exige JWT válido e o CORS já libera `GET`.
- **Alternatives considered**:
  - Adicionar `@GetMapping("/aniversariantes")` diretamente em `ClienteController`: obrigaria alterar os testes `@WebMvcTest(ClienteController.class)` existentes para mockar `AniversarianteService` ou `Clock`, aumentando acoplamento sem ganho.
  - Expor em `/aniversariantes` na raiz: divergiria do escopo solicitado explicitamente (`GET /clientes/aniversariantes` no módulo `cliente`).

---

## R2 — Parâmetro `periodo`, Enum `PeriodoAniversariante` e Validação Estrita (`400 Bad Request`)

- **Decision**: Criar o enum `PeriodoAniversariante` (`DIA`, `SEMANA`) em `com.br.lfp.jujubas.cliente.dto` com método estático `fromParam(String raw)` e a exceção de domínio `InvalidAniversariantePeriodoException` em `com.br.lfp.jujubas.cliente.exception`. O controller recebe `@RequestParam(name = "periodo", required = false) String periodo` e delega a conversão ao serviço:
  - `periodo == null` (parâmetro omitido na query string): assume `DIA` como padrão.
  - `periodo.trim()` case-insensitive igual a `"DIA"` ou `"SEMANA"`: retorna o respectivo valor do enum.
  - Valor em branco (`""`, `"   "`) ou não reconhecido (ex.: `"MES"`, `"ANO"`, `"123"`): lança `InvalidAniversariantePeriodoException("Parâmetro 'periodo' inválido. Valores permitidos: DIA, SEMANA.")`, traduzido por `ClienteExceptionHandler` para HTTP `400 Bad Request` no formato padrão `ApiErrorResponse` (sem stack trace e sem erro `500`).
- **Rationale**:
  - Receber `String` e fazer parsing explícito via `fromParam` evita comportamentos inconsistentes do binding padrão de enums do Spring (em que `?periodo=` vazio pode virar `null` silenciosamente e `?periodo=dia` em minúsculas retorna erro genérico de `TypeMismatch`).
  - Reutiliza o mesmo padrão de exceção específica de filtro já adotado no módulo `agenda` (`InvalidAgendaFilterException` → `400 Bad Request`).
- **Alternatives considered**:
  - Bind direto `@RequestParam(defaultValue = "DIA") PeriodoAniversariante periodo`: rejeitaria `?periodo=dia` (case-sensitive por padrão) com mensagem técnica genérica de conversão de tipo e mascararia `?periodo=` vazio como default `DIA`.
  - Aceitar aliases adicionais como `HOJE`: manter apenas `DIA` e `SEMANA` mantém o contrato OpenAPI enxuto e alinhado à spec (`FR-001`, `FR-008`).

---

## R3 — Service Dedicado `AniversarianteService` e Relógio Determinístico (`Clock`)

- **Decision**: Criar `AniversarianteService` em `com.br.lfp.jujubas.cliente.service` (`@Service`, `@Transactional(readOnly = true)` em `listarAniversariantes(String periodoParam)`), injetando `ClienteRepository` e `AuthenticatedUserProvider` via construtor público anotado com `@Autowired` que delega para um construtor package-private recebendo `java.time.Clock` (padrão `Clock.systemDefaultZone()`).
- **Rationale**:
  - Replica fielmente o padrão consagrado em `RetornoPendenteService` (card `[S4-01]`), mantendo `ClienteService` focado no CRUD.
  - Habilita testes unitários 100% determinísticos com `Clock.fixed(...)` para validar dia atual, janela semanal, viradas de mês (28/29/30/31 dias), virada de ano (dezembro → janeiro) e anos bissextos/não bissextos (`29/02`), sem criar bean global de `Clock` nem alterar `JujubasApplication`.
- **Alternatives considered**:
  - Adicionar o método em `ClienteService`: aumentaria o acoplamento do CRUD com regras temporais e obrigaria ajustar testes unitários existentes.
  - Chamar `LocalDate.now()` diretamente: tornaria testes de fronteira de virada de mês/ano frágeis e dependentes do relógio da máquina.

---

## R4 — Contrato do DTO de Saída (`AniversarianteResponse`)

- **Decision**: Criar o record Java imutável `AniversarianteResponse` em `com.br.lfp.jujubas.cliente.dto` com os campos JSON camelCase:
  `id` (`Long`), `nome` (`String`), `telefone` (`String`), `dataNascimento` (`LocalDate`), `diaAniversario` (`String`, formato `dd/MM`) e `aniversarioHoje` (`boolean`).
- **Rationale**:
  - Mantém total consistência com a convenção JSON camelCase de `ClienteResponse`, `ServicoResponse`, `AtendimentoResponse` e `RetornoPendenteResponse`.
  - Entrega em estrutura achatada tudo o que o Dashboard e o botão rápido de WhatsApp precisam (`telefone` íntegro para montagem de `wa.me` no frontend, `diaAniversario` formatado para exibição e `aniversarioHoje` para destaque visual).
  - Nunca expõe a entidade JPA `Cliente`, a conta proprietária `Usuario`, `ativo` nem `observacoesGerais`.
- **Alternatives considered**:
  - Reutilizar `ClienteResponse`: não possui `diaAniversario` nem `aniversarioHoje`, além de expor `observacoesGerais` desnecessariamente no card do Dashboard.
  - Retornar `snake_case`: quebraria a padronização de todos os endpoints REST existentes no backend.

---

## R5 — Query JPQL Portável, Projeção Leve e Ordenação Cronológica Real

- **Decision**: Criar o record de projeção interna `AniversarianteCandidato(Long id, String nome, String telefone, LocalDate dataNascimento)` em `com.br.lfp.jujubas.cliente.repository` e adicionar `findCandidatosAniversariantes(...)` em `ClienteRepository` usando funções padrão JPQL `EXTRACT(MONTH FROM c.dataNascimento)` e `EXTRACT(DAY FROM c.dataNascimento)`:
  - Filtra explicitamente `c.usuario.id = :usuarioId`, `c.ativo = true` e `c.dataNascimento IS NOT NULL`.
  - Seleciona a janela de mês/dia com duas ramificações seguras (janela no mesmo mês ou janela cruzando mês/ano):
    `((EXTRACT(MONTH FROM c.dataNascimento) = :mesInicio AND EXTRACT(DAY FROM c.dataNascimento) BETWEEN :diaInicio AND :diaFimMesInicio) OR (:cruzaMes = true AND EXTRACT(MONTH FROM c.dataNascimento) = :mesFim AND EXTRACT(DAY FROM c.dataNascimento) BETWEEN 1 AND :diaFim))`.
  - No `AniversarianteService`, construir `Map<MonthDay, Integer>` para cada data da janela (`0` para `DIA`; `0..6` para `SEMANA`), ignorar defensivamente qualquer registro com `dataNascimento == null` ou fora do mapa, definir `aniversarioHoje = (offset == 0)`, formatar `diaAniversario` como `dd/MM`, e ordenar por `offset ASC`, depois `nome` case-insensitive ASC (com desempate natural `String::compareTo`), depois `id ASC`.
- **Rationale**:
  - Executa **uma única consulta SQL** aproveitando o índice existente `idx_cliente_usuario_ativo (usuario_id, ativo)`, zero `N+1` e compatível com `spring.jpa.open-in-view=false`.
  - JPQL 100% portável (sem funções proprietárias como `TO_CHAR` ou `MAKE_DATE` do PostgreSQL).
  - Usa `hoje.lengthOfMonth()` para limitar `:diaFimMesInicio` e `MonthDay` em memória, garantindo precisão absoluta em meses de 28, 29, 30 e 31 dias, em anos bissextos/não bissextos (`29/02`) e em viradas de ano (`29/12`, `30/12`, `31/12`, `01/01`, `02/01`...).
  - A filtragem defensiva `dataNascimento == null` no serviço garante segurança dupla mesmo em cenários de mock ou regressão.
- **Alternatives considered**:
  - `ORDER BY EXTRACT(MONTH...), EXTRACT(DAY...)` direto no banco: incorreto em viradas de ano (colocaria `01/01` antes de `31/12`).
  - Carregar todas as clientes ativas e filtrar 100% em Java: traria dados desnecessários (incluindo `observacoes_gerais TEXT`) à medida que a carteira cresce.
  - Native query com `TO_CHAR(data_nascimento, 'MM-DD')`: acoplaria o repositório ao PostgreSQL sem ganho funcional.

---

## R6 — Zero Novas Dependências, Zero Migrations e Atualização da Collection Postman

- **Decision**: Não alterar `backend/pom.xml` e não criar nova migration Flyway (`V1` e `V2` já contemplam `cliente.data_nascimento`, `cliente.ativo`, `idx_cliente_usuario` e `idx_cliente_usuario_ativo`). Atualizar `backend/docs/postman/software-da-juju.postman_collection.json` (metadados `info.name`/`info.description` para 22 endpoints) e adicionar a pasta **`09 - Aniversariantes (Dia e Semana)`** com 5 requisições reutilizando exclusivamente as variáveis existentes (`{{baseUrl}}`, `{{tokenA}}`, `{{tokenB}}`), sem credenciais hardcoded:
  1. Listar aniversariantes do dia (`GET {{baseUrl}}/clientes/aniversariantes?periodo=DIA`, `tokenA`, espera `200`).
  2. Listar aniversariantes da semana (`GET {{baseUrl}}/clientes/aniversariantes?periodo=SEMANA`, `tokenA`, espera `200`).
  3. Verificar isolamento de domínio (`GET {{baseUrl}}/clientes/aniversariantes?periodo=SEMANA`, `tokenB`, espera `200` sem clientes de A).
  4. Validar período inválido (`GET {{baseUrl}}/clientes/aniversariantes?periodo=MES`, `tokenA`, espera `400`).
  5. Bloqueio sem autenticação (`GET {{baseUrl}}/clientes/aniversariantes?periodo=DIA`, sem `Authorization`, espera `401`).
- **Rationale**: Preserva a organização modular e o padrão de evolução da collection Postman consolidado nas Semanas 2, 3 e 4 (`01` a `08`).
- **Alternatives considered**: Criar um índice funcional em `(EXTRACT(MONTH FROM data_nascimento), EXTRACT(DAY FROM data_nascimento))` via `V4`: prematuro para o volume de MVP (até ~1.000 clientes por profissional); o índice existente `idx_cliente_usuario_ativo` já reduz drasticamente o escopo da varredura.

---

## R7 — Estratégia de Testes Automatizados Espelhados no Módulo `cliente`

- **Decision**: Adicionar três suítes espelhando exatamente os subpacotes alterados em `backend/src/test/java/com/br/lfp/jujubas/cliente/`:
  1. `repository/AniversarianteQueryContractTest.java`: valida estruturalmente a anotação `@Query` (projeção `AniversarianteCandidato`, `c.usuario.id = :usuarioId`, `c.ativo = true`, `c.dataNascimento IS NOT NULL`, `EXTRACT(MONTH`, `EXTRACT(DAY`, duas ramificações com `:cruzaMes`).
  2. `service/AniversarianteServiceTest.java`: testes unitários determinísticos com `Clock.fixed(...)` validando `@Transactional(readOnly = true)`, default `DIA` quando omitido, parsing case-insensitive, erro `InvalidAniversariantePeriodoException` para branco/inválido, desconsideração do ano de nascimento, `SEMANA` (`hoje`..`hoje+6`), virada de mês (28/29/30/31 dias), virada de ano com ordenação cronológica correta (`dezembro` antes de `janeiro`), `29/02` em ano bissexto e não bissexto, `dataNascimento == null` ignorada sem erro, `aniversarioHoje`, `diaAniversario` (`dd/MM`), desempates (`nome` case-insensitive ASC e `id` ASC), lista vazia e resolução via `AuthenticatedUserProvider`.
  3. `controller/AniversarianteContractTest.java`: `@WebMvcTest(controllers = { AniversarianteController.class, ClienteController.class })` com `SecurityConfig` e `JwtService` reais comprovando precedência de `/clientes/aniversariantes` sobre `/clientes/{id}`, `200 OK` para `DIA`, `SEMANA`, omitido e `[]`, contrato JSON limpo (sem `usuario`, `usuarioId`, `ativo`, `observacoesGerais`), `400 Bad Request` para `periodo` inválido/em branco (sem trace e sem `500`), `401 Unauthorized` para token ausente/malformado/adulterado/expirado sem consultar repositório, e isolamento estrito entre Cabeleireira A e B.
- **Rationale**: Combina execução rápida/offline (`.\mvnw.cmd test` sem PostgreSQL externo) com validação real da camada de segurança Spring Security + JWT e da precedência de rotas MVC, mantendo os testes existentes de `cliente` intactos e verdes.
- **Alternatives considered**: Testes que exigem banco PostgreSQL externo no Maven: impediriam validação local offline/CI sem container.
