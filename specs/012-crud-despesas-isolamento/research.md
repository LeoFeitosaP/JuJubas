# Research: CRUD Completo de Despesas do Salão (`[S4-03]`)

**Feature**: `012-crud-despesas-isolamento` | **Date**: `2026-12-24` | **Plan**: [plan.md](./plan.md)

Este documento consolida as decisões técnicas da Fase 0 para implementar o CRUD completo de despesas do salão no módulo `financeiro` com isolamento estrito por cabeleireira autenticada. Todos os pontos técnicos foram resolvidos; não há esclarecimentos pendentes.

---

### R1 — Isolamento Modular Estrito em `financeiro` e Dependências Acíclicas

- **Decision**: Concentrar todos os artefatos de produção desta entrega em `backend/src/main/java/com/br/lfp/jujubas/financeiro/` (`dto`, `exception`, `repository`, `service`, `controller`) e todos os testes em `backend/src/test/java/com/br/lfp/jujubas/financeiro/` (`repository`, `service`, `controller`), reutilizando apenas os contratos públicos do módulo `auth` (`Usuario`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `ApiErrorResponse`, `OpenApiConfig` e `GlobalSecurityExceptionHandler`). O grafo de dependências permanece estritamente acíclico (`financeiro -> auth`). Nenhuma alteração é feita em `auth`, `cliente`, `catalogo`, `agenda` ou `backend/pom.xml`.
- **Rationale**: Respeita integralmente o estilo arquitetural de Monólito Modular definido na Constituição e a restrição explícita do card `[S4-03]`. O `SecurityConfig` já exige autenticação JWT em `anyRequest().authenticated()` e libera os métodos `GET`, `POST`, `PUT`, `DELETE` e `OPTIONS` no CORS.
- **Alternatives considered**:
  - *Criar um módulo transversal `common` ou `shared`*: descartado por alterar a estrutura de cinco domínios aprovada e gerar over-engineering para o MVP.
  - *Centralizar regras de exceção de filtro em `GlobalSecurityExceptionHandler` (`auth`)*: descartado para evitar acoplamento `auth -> financeiro` e seguir o padrão já consolidado em `ClienteExceptionHandler`, `ServicoExceptionHandler` e `AtendimentoExceptionHandler`.

---

### R2 — Preservação de `Despesa.java` e Zero Migrations Flyway (Obrigatoriedade de `categoria` no DTO)

- **Decision**: Manter `backend/src/main/java/com/br/lfp/jujubas/financeiro/entity/Despesa.java` e a migration `V1__criar_tabelas_iniciais.sql` completamente inalterados. Aplicar a obrigatoriedade de `categoria` exclusivamente no DTO de entrada `DespesaRequest` (`@NotBlank`, `@Size(max = 100)`), tratando `categoria` como texto livre estruturado (com `trim()` ao persistir), sem enum fechado.
- **Rationale**:
  - A tabela `despesa` já existe desde `V1__criar_tabelas_iniciais.sql` com `id`, `usuario_id`, `descricao VARCHAR(255) NOT NULL`, `valor NUMERIC(10, 2) NOT NULL`, `data DATE NOT NULL`, `categoria VARCHAR(100)`, `fk_despesa_usuario` e `idx_despesa_usuario`.
  - O teste existente `DomainEntitiesMappingTest` valida explicitamente uma instância de `Despesa` com `categoria == null` (`despesaSemCategoria`). Alterar a entidade para `@NotBlank` em `categoria` quebraria esse teste existente sem necessidade de alterar o schema.
  - O schema `categoria VARCHAR(100)` no PostgreSQL continua compatível com `spring.jpa.hibernate.ddl-auto=validate` e com registros legados eventualmente sem categoria, enquanto toda criação e atualização via API exige `categoria` não vazia.
  - O uso de texto livre estruturado para `categoria` acompanha exatamente o padrão consolidado em `ServicoRequest.categoria` (`[S2-03]`).
- **Alternatives considered**:
  - *Adicionar migration `V4` tornando `despesa.categoria NOT NULL` e anotar `@NotBlank` em `Despesa.java`*: descartado porque exigiria alterar `DomainEntitiesMappingTest`, poderia quebrar bases existentes com `categoria` nula e adicionaria migration desnecessária.
  - *Criar um enum fechado `CategoriaDespesa`*: descartado por restringir a organização de custos de cada cabeleireira e divergir da modelagem `String categoria` já existente em `Despesa.java`.

---

### R3 — Precisão Monetária com `BigDecimal` e Normalização de Escala

- **Decision**: Utilizar exclusivamente `BigDecimal` para `valor` em `DespesaRequest`, `DespesaResponse`, `DespesaService` e `Despesa`. Validar no DTO com `@NotNull`, `@DecimalMin(value = "0.01")` e `@Digits(integer = 8, fraction = 2)`. Normalizar na camada de serviço com `valor.setScale(2, RoundingMode.UNNECESSARY)` (mesmo padrão de `ServicoService.normalizarPreco`).
- **Rationale**:
  - Garante precisão exata de centavos (`NUMERIC(10, 2)`), permitindo de `0.01` até `99999999.99`.
  - Converte entradas equivalentes como `100` → `100.00` e `85.5` → `85.50` sem perder precisão.
  - Rejeita `0`, `0.00`, valores negativos, valores com mais de 2 casas decimais (`99.999`) ou mais de 8 dígitos inteiros com `400 Bad Request`, sem arredondamentos silenciosos.
- **Alternatives considered**:
  - *Usar `RoundingMode.HALF_UP` ao normalizar*: descartado por mascarar entradas inválidas com 3+ casas decimais em vez de rejeitá-las na validação.
  - *Usar `double` ou `float`*: proibido explicitamente pela Constituição e pelos requisitos do card.

---

### R4 — Filtragem Opcional por Período (`inicio`/`fim`) e `categoria` Segura para PostgreSQL

- **Decision**: Declarar **8 métodos `@Query` JPQL explícitos e tipados** em `DespesaRepository` cobrindo todas as combinações opcionais de `inicio` (`LocalDate`), `fim` (`LocalDate`) e `categoria` (`String`), preservando integralmente os 4 métodos legados (`findAllByUsuarioId`, `findByIdAndUsuarioId`, `existsByIdAndUsuarioId`, `deleteByIdAndUsuarioId`). Todas as novas queries incluem `WHERE d.usuario.id = :usuarioId` e `ORDER BY d.data DESC, d.id DESC`, utilizando `LOWER(d.categoria) = LOWER(:categoria)` quando o filtro de categoria estiver presente. Na camada de serviço:
  - `categoria` nula ou em branco é normalizada para `null` (filtro omitido); caso contrário recebe `trim()`.
  - `inicio != null && fim != null && inicio.isAfter(fim)` lança `InvalidDespesaFilterException` (`400 Bad Request`).
  - Os limites `inicio` e `fim` são **inclusivos** (`d.data >= :inicio` e `d.data <= :fim`).
- **Rationale**:
  - Evita falhas conhecidas do PostgreSQL/Hibernate com parâmetros opcionais nulos em JPQL (`could not determine data type of parameter` e `function lower(bytea) does not exist`).
  - Evita datas sentinela (`LocalDate.MIN` / `LocalDate.MAX`), que ultrapassam o intervalo válido do tipo `DATE` no PostgreSQL.
  - Mantém consistência direta com os repositórios existentes (`ServicoRepository` e `AtendimentoRepository`).
  - Facilita verificação estrutural via reflexão (`DespesaQueryContractTest`) e stubs limpos com Mockito nos testes `@WebMvcTest`.
- **Alternatives considered**:
  - *Única query JPQL com `(:param IS NULL OR ...)`*: descartada pelo risco real de erro de inferência de tipo no PostgreSQL.
  - *JPA `Specification` / Criteria API*: descartada por adicionar verbosidade e complexidade desnecessárias para apenas 3 filtros opcionais.
  - *Filtragem em memória após `findAllByUsuarioId`*: descartada por transferir registros desnecessários do banco para a aplicação à medida que o histórico de despesas cresce.

---

### R5 — Exclusão Física com Dupla Verificação de Propriedade e Anti-Enumeração (`404`)

- **Decision**: Implementar exclusão física (definitiva) em `DespesaService.excluir(Long id)` em duas etapas dentro da mesma transação:
  1. Validar existência e posse via `domainOwnershipGuard.requireOwned(despesaRepository.findByIdAndUsuarioId(id, usuarioId), "Despesa")`, lançando `DomainResourceNotFoundException` (`404 Not Found`) de forma uniforme para IDs inexistentes, já excluídos ou pertencentes a outra cabeleireira.
  2. Executar `despesaRepository.deleteByIdAndUsuarioId(despesa.getId(), usuarioId)` (defesa em profundidade).
  O controller retorna `204 No Content` sem corpo.
- **Rationale**:
  - Diferentemente de `Cliente` e `Servico` (que usam exclusão lógica por possuírem FK em `atendimento` e `item_atendimento`), nenhuma tabela referencia `despesa`.
  - Lançamentos excluídos por engano precisam deixar de compor o abatimento de despesas no fechamento financeiro futuro (`[S4-04]`).
  - Mantém a política anti-enumeração do card `[S2-01]` (`404 Not Found` uniforme, sem revelar existência de despesas de outras contas).
- **Alternatives considered**:
  - *Exclusão lógica com migration `ativo`*: descartada por exigir migration sem necessidade de integridade referencial e divergir da especificação funcional (`FR-009`).
  - *Retornar `403 Forbidden` para ID de outra cabeleireira*: descartado por permitir enumeração de IDs e divergir do padrão adotado em `DomainOwnershipGuard`, `cliente`, `catalogo` e `agenda`.

---

### R6 — Tratamento Global de Erros e `DespesaExceptionHandler` (Zero `500`)

- **Decision**: Criar `DespesaExceptionHandler` anotado com `@RestControllerAdvice(assignableTypes = DespesaController.class)` e `@Order(Ordered.HIGHEST_PRECEDENCE)`, tratando:
  - `InvalidDespesaFilterException` → `400 Bad Request` (`ApiErrorResponse`).
  - `MethodArgumentTypeMismatchException` (ex.: `id=abc`, `inicio=data-invalida`, `fim=2026-99-99`) → `400 Bad Request` (`ApiErrorResponse`).
  Os demais erros previstos continuam delegados ao `GlobalSecurityExceptionHandler` (`MethodArgumentNotValidException` → `400`, `HttpMessageNotReadableException` → `400`, `DomainResourceNotFoundException` → `404`, `HttpRequestMethodNotSupportedException` → `405`, `HttpMediaTypeNotSupportedException` → `415`) e aos handlers do Spring Security (`401` / `403`).
- **Rationale**: Espelha exatamente `ClienteExceptionHandler`, `ServicoExceptionHandler` e `AtendimentoExceptionHandler`, mantendo `ApiErrorResponse` padronizado em toda a API e zero `500 Internal Server Error` nos fluxos previstos.
- **Alternatives considered**:
  - *Tratar `InvalidDespesaFilterException` em `GlobalSecurityExceptionHandler`*: descartado para não criar dependência `auth -> financeiro`.

---

### R7 — Estratégia de Testes Espelhados em `financeiro/`

- **Decision**: Criar 3 suítes de testes em `backend/src/test/java/com/br/lfp/jujubas/financeiro/` espelhando os pacotes de produção:
  1. `repository/DespesaQueryContractTest.java`: inspeção estrutural via reflexão das 8 `@Query` JPQL (garantindo filtro `d.usuario.id = :usuarioId`, `ORDER BY d.data DESC, d.id DESC`, `LOWER(d.categoria) = LOWER(:categoria)` e ausência de mutação dos 4 métodos legados).
  2. `service/DespesaServiceTest.java`: testes unitários JUnit 5 + Mockito cobrindo criação (com trim e escala monetária), roteamento para cada um dos 8 métodos de consulta, normalização de `categoria` em branco, validação `inicio > fim`, detalhamento, atualização, exclusão física e `DomainResourceNotFoundException` anti-enumeração.
  3. `controller/DespesaControllerSecurityAndIsolationTest.java`: `@WebMvcTest` com `SecurityConfig`, `JwtService`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, `GlobalSecurityExceptionHandler`, `AuthenticatedUserProvider`, `DomainOwnershipGuard`, `DespesaService` e `DespesaExceptionHandler` reais, cobrindo `POST/GET/PUT/DELETE /despesas`, `201`/`Location`, `200`, `204`, `400` (payload inválido, valor `0`/negativo/3 decimais, JSON malformado, `id` não numérico, `inicio > fim`, data malformada), `401` (sem token, malformado, assinatura inválida, expirado), `404` (ID inexistente, excluído e acesso cruzado A↔B) e ignorando `usuarioId` forjado no payload/query.
- **Rationale**: `backend/pom.xml` não possui H2 nem Testcontainers; essa estratégia replica o padrão consolidado em `cliente`, `catalogo` e `agenda` e permite execução rápida e determinística via `.\mvnw.cmd test`.
- **Alternatives considered**:
  - *Adicionar H2 ou Testcontainers*: descartado por introduzir novas dependências fora do escopo do card e exigir alteração em `backend/pom.xml` (ou Docker disponível em todos os ambientes).

---

### R8 — Atualização da Collection e Environment Postman Versionados

- **Decision**: Atualizar:
  - `backend/docs/postman/software-da-juju.postman_collection.json`: atualizar metadados (27 endpoints, Semanas 2, 3 e 4), adicionar variáveis de coleção `despesaId` e `despesaIdB` (vazias), e criar a pasta **`10 - Despesas (Financeiro)`** com requests sequenciais e scripts de teste cobrindo:
    1. Criar despesa principal (`POST /despesas` → `201`, salva `{{despesaId}}`)
    2. Criar despesa secundária em data/categoria distinta (`POST /despesas` → `201`, para validar ordenação e filtros)
    3. Criar despesa da Cabeleireira B (`POST /despesas` com `{{tokenB}}` → `201`, salva `{{despesaIdB}}`)
    4. Listar todas as despesas (`GET /despesas` → `200`, ordenação decrescente por `data`, sem vazamento da B)
    5. Listar despesas com filtro de período (`GET /despesas?inicio=...&fim=...` → `200`)
    6. Listar despesas com filtro de categoria case-insensitive (`GET /despesas?categoria=...` → `200`)
    7. Listar despesas com filtros combinados (`GET /despesas?inicio=...&fim=...&categoria=...` → `200`)
    8. Listar despesas com período invertido (`GET /despesas?inicio=...&fim=...` → `400`)
    9. Detalhar despesa por ID (`GET /despesas/{{despesaId}}` → `200`)
    10. Atualizar despesa (`PUT /despesas/{{despesaId}}` → `200`)
    11. Criar despesa com payload inválido (`POST /despesas` com `valor: 0` e campos em branco → `400`)
    12. Detalhar ID inexistente (`GET /despesas/999999` → `404`)
    13. Isolamento cross-tenant (`GET /despesas/{{despesaIdB}}` com `{{token}}` → `404`)
    14. Excluir despesa (`DELETE /despesas/{{despesaId}}` → `204`)
    15. Confirmar exclusão (`GET /despesas/{{despesaId}}` → `404`)
  - `backend/docs/postman/software-da-juju-local.postman_environment.json`: adicionar chaves `despesaId` e `despesaIdB` com valores vazios.
  Todas as requisições reutilizam exclusivamente `{{baseUrl}}`, `{{token}}`, `{{tokenB}}`, `{{despesaId}}` e `{{despesaIdB}}`, sem credenciais hardcoded.
- **Rationale**: Atende integralmente ao item 4 do escopo funcional e mantém o padrão de documentação executável das pastas `01`–`09`.
- **Alternatives considered**:
  - *Criar uma collection Postman separada só para despesas*: descartado porque o repositório mantém uma única collection unificada versionada em `backend/docs/postman/`.
