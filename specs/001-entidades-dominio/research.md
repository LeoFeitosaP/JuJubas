# Pesquisa Técnica (Phase 0): Entidades de Domínio do Software da Juju

**Feature**: `001-entidades-dominio` | **Data**: 2026-12-11 | **Plano**: [plan.md](./plan.md)

Este documento consolida todas as decisões técnicas da Fase 0 para implementar as entidades JPA e o enum de domínio dos cards `[S1-03]`, `[S1-04]` e `[S1-05]` com compatibilidade estrita no `spring.jpa.hibernate.ddl-auto=validate`.

---

## 1. Versão do Spring Boot (`4.2.0` no `pom.xml` vs Constituição "Spring Boot 3")

- **Decision**: Manter o parent `org.springframework.boot:spring-boot-starter-parent:4.2.0` já inicializado em `backend/pom.xml`, com Java 21 e as APIs padrão `jakarta.persistence.*` e `jakarta.validation.*`.
- **Rationale**: O projeto já foi criado com Spring Boot `4.2.0` (Jakarta EE 11 / Hibernate 7 / Flyway PostgreSQL / Lombok configurados no `maven-compiler-plugin`). Todas as anotações de mapeamento JPA, `FetchType.LAZY`, `@Enumerated(EnumType.STRING)`, `BigDecimal`, `LocalDate`, `LocalDateTime` e Jakarta Bean Validation seguem exatamente o mesmo contrato da geração Spring Boot 3+, sem exigir downgrade nem introduzir risco de quebra nas dependências já configuradas no `pom.xml`.
- **Alternatives considered**:
  - *Rebaixar `spring-boot-starter-parent` para `3.4.x`*: descartado por gerar retrabalho desnecessário de compatibilização com `springdoc-openapi-starter-webmvc-ui:3.2.1` e starters de teste já gerados no `pom.xml`.

---

## 2. Mapeamento de Colunas `TEXT` no PostgreSQL com `ddl-auto=validate`

- **Decision**: Mapear colunas de texto longo (`Cliente.observacoesGerais` -> `observacoes_gerais` e `Atendimento.anotacoesTecnicas` -> `anotacoes_tecnicas`) com `String` + `@Column(name = "...", columnDefinition = "TEXT")`, proibindo explicitamente o uso de `@Lob`.
- **Rationale**: No Hibernate 6/7 com dialeto PostgreSQL, `@Lob` sobre `String` mapeia para tipo `oid` / `CLOB` em vez de `TEXT`, causando falha imediata de validação de schema (`SchemaManagementException`) quando `spring.jpa.hibernate.ddl-auto=validate` verifica uma coluna PostgreSQL declarada como `TEXT` na migration V1.
- **Alternatives considered**:
  - *Usar `@Lob` com `@JdbcTypeCode(SqlTypes.LONGVARCHAR)`*: funciona, porém adiciona dependência específica de Hibernate (`org.hibernate.annotations.JdbcTypeCode`) sem benefício frente ao padrão simples `@Column(columnDefinition = "TEXT")`.
  - *Usar apenas `@Column(length = 4000)` sem `columnDefinition`*: falha no `ddl-auto=validate` por esperar `varchar(4000)` contra `text` no PostgreSQL.

---

## 3. Estratégia de Lombok e `equals` / `hashCode` / `toString` em Entidades JPA

- **Decision**: Utilizar `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor` e `@Builder` (com `@Builder.Default` em atributos inicializados) nas entidades JPA, proibindo `@Data` e `@EqualsAndHashCode` automáticos. Implementar `equals` seguro para proxies do Hibernate (comparando `id != null` após verificação de tipo compatível) e `hashCode` constante baseado em classe (`getClass().hashCode()`), além de `@ToString(exclude = ...)` ou implementação sem associações `LAZY`.
- **Rationale**: `@Data` gera `equals`/`hashCode` usando todos os campos (inclusive associações `LAZY` e o `id` mutável após persistência), o que quebra conjuntos (`Set`), provoca carregamento ávido acidental ou `LazyInitializationException` fora de sessão e gera recursão infinita entre `Atendimento` e `ItemAtendimento`. O `hashCode` constante por classe mantém estabilidade antes e depois do `persist()`/`IDENTITY` e funciona corretamente com proxies do Hibernate.
- **Alternatives considered**:
  - *Usar `@Data` com `@EqualsAndHashCode(onlyExplicitlyIncluded = true)`*: ainda exige cuidado extra com `toString` e `@Builder`; usar `@Getter`/`@Setter` explícitos com `equals`/`hashCode` controlado é mais transparente e previsível para revisão de código.
  - *Não usar Lombok (escrever getters/setters manualmente)*: gera boilerplate excessivo contrariando a dependência Lombok já configurada no `pom.xml` e a diretriz de pragmatismo da Constituição.

---

## 4. Relacionamentos `@ManyToOne` com `FetchType.LAZY` e `spring.jpa.open-in-view=false`

- **Decision**: Configurar **todos** os relacionamentos `@ManyToOne` em `Cliente`, `Servico`, `Atendimento`, `ItemAtendimento` e `Despesa` com `@ManyToOne(fetch = FetchType.LAZY, optional = false)` e `@JoinColumn(name = "...", nullable = false)`. Além disso, adicionar `spring.jpa.open-in-view=false` em `backend/src/main/resources/application.properties` junto a `spring.jpa.hibernate.ddl-auto=validate`.
- **Rationale**: Por padrão na especificação JPA, `@ManyToOne` assume `FetchType.EAGER`, o que viola os critérios de conclusão (FR-012 / SC-005) ao disparar consultas extras para carregar `Usuario`, `Cliente`, `Atendimento` ou `Servico` sempre que uma entidade filha é lida. Desabilitar o *Open Session in View* (`spring.jpa.open-in-view=false`) também elimina o alerta padrão do Spring Boot na inicialização e garante fronteiras explícitas de carregamento preguiçoso.
- **Alternatives considered**:
  - *Manter `open-in-view` no padrão (`true`)*: mascara acessos acidentais a associações `LAZY` fora da camada transacional e mantém warning ativo no boot.

---

## 5. Composição Bidirecional `Atendimento` ↔ `ItemAtendimento`

- **Decision**: Mapear `Atendimento.itens` como `@OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)` inicializado com `new ArrayList<>()` (e `@Builder.Default`), oferecendo métodos auxiliares `adicionarItem(ItemAtendimento item)` e `removerItem(ItemAtendimento item)` na entidade `Atendimento` para sincronizar os dois lados da relação (`item.setAtendimento(this)` / `item.setAtendimento(null)`).
- **Rationale**: Atende diretamente ao requisito FR-009 (propagação do ciclo de vida e remoção automática de itens órfãos quando desvinculados ou na exclusão do atendimento) e evita o bug clássico de itens gravados com `atendimento_id` nulo ou não removidos da coleção gerenciada pelo Hibernate.
- **Alternatives considered**:
  - *Mapeamento unidirecional apenas em `ItemAtendimento`*: exigiria exclusão manual via repositório futuro e não atenderia ao mapeamento explícito solicitado (`@OneToMany(mappedBy = "atendimento", cascade = CascadeType.ALL, orphanRemoval = true)`).

---

## 6. Precisão Monetária, Temporal, Enum e Valores Padrão (`@PrePersist`)

- **Decision**:
  - Valores monetários (`precoPadrao`, `valorTotal`, `precoPraticado`, `valor`): `BigDecimal` com `@Column(name = "...", nullable = false, precision = 10, scale = 2)`.
  - Datas de calendário sem hora (`Cliente.dataNascimento`, `Despesa.data`): `LocalDate`.
  - Data e hora (`Usuario.criadoEm`, `Atendimento.dataHora`): `LocalDateTime`.
  - Enum `StatusAtendimento`: valores `AGENDADO`, `CONCLUIDO`, `CANCELADO`, mapeado em `Atendimento.status` com `@Enumerated(EnumType.STRING)` e `@Column(name = "status", nullable = false, length = 50)`.
  - Inicialização padrão no domínio via `@PrePersist`:
    - `Usuario.criadoEm`: preenchido com `LocalDateTime.now()` quando nulo (além de `updatable = false`).
    - `Atendimento.status`: preenchido com `StatusAtendimento.AGENDADO` quando nulo.
    - `Atendimento.valorTotal`: preenchido com `new BigDecimal("0.00")` quando nulo (também definido como default de campo com `@Builder.Default`).
- **Rationale**: Garante alinhamento estrito com a Seção 5 da Constituição (zero `float`/`double`), compatibilidade com as colunas `NUMERIC(10, 2)`, `DATE`, `TIMESTAMP` e `VARCHAR(50)` da migration V1, e coerência entre estado em memória antes da persistência e defaults de banco (`DEFAULT CURRENT_TIMESTAMP`, `DEFAULT 'AGENDADO'`, `DEFAULT 0.00`).
- **Alternatives considered**:
  - *Usar `@CreationTimestamp` do Hibernate em `Usuario.criadoEm`*: acopla a entidade a anotação proprietária do Hibernate, enquanto `@PrePersist` usa JPA padrão e permite definir valor explícito em testes.

---

## 7. Regularização da Migration `V1__criar_tabelas_iniciais.sql` (Pré-requisito de Validação)

- **Decision**: Antes de validar a aplicação com Flyway + `ddl-auto=validate`, regularizar o arquivo de migration V1 já existente no repositório:
  1. Mover o conteúdo do caminho aninhado incorreto `backend/src/main/resources/db/migration/V1/_/_criar/_tabelas/_iniciais.sql` para o arquivo plano `backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql` (removendo os diretórios espúrios `V1/_/...`).
  2. Corrigir os dois erros de sintaxe SQL presentes no rascunho atual: vírgula extra após `criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,` na definição de `usuario`, e ausência de `;` ao final de `CREATE TABLE cliente (...)`.
  3. Remover `NOT NULL` de `cliente.data_nascimento` e `servico.dias_recorrencia`, tornando ambos anuláveis (`DATE` e `INTEGER`) conforme a solicitação SDD e a Constituição (Seção 5, que exige tratar `data_nascimento` nula sem erro na filtragem de aniversariantes).
- **Rationale**: Sem essas 3 correções, o Flyway não descobre a migration no diretório padrão (por causa das barras no nome), o PostgreSQL rejeita o SQL por erro de sintaxe e a regra de opcionalidade de `dataNascimento` e `diasRecorrencia` entra em conflito com o banco.
- **Alternatives considered**:
  - *Criar uma migration `V2` para alterar nulabilidade*: desnecessário enquanto a `V1` ainda não foi aplicada nem commitada (`?? backend/src/main/resources/db/` no `git status`), além de a `V1` atual nem compilar sintaticamente no PostgreSQL.

---

## 8. Estratégia de Validação (Testes Unitários + Startup Validation)

- **Decision**: Validar a entrega em duas camadas complementares:
  1. **Testes unitários rápidos (JUnit 5 + reflexão/Jakarta Validation, sem depender de banco externo)**: verificar para todas as 6 entidades que `@Entity`, `@Table`, `@Column`, `@JoinColumn`, `precision = 10`, `scale = 2`, `columnDefinition = "TEXT"`, `@Enumerated(EnumType.STRING)`, `FetchType.LAZY` em **todos** os `@ManyToOne`, `cascade = CascadeType.ALL` + `orphanRemoval = true` em `Atendimento.itens`, comportamentos de `@PrePersist`, helpers `adicionarItem`/`removerItem`, `equals`/`hashCode` seguro e restrições Bean Validation atendem exatamente ao `data-model.md`.
  2. **Validação de inicialização contra PostgreSQL (Flyway + `ddl-auto=validate`)**: executar a aplicação Spring Boot com `.env` válido para comprovar a aplicação da `V1__criar_tabelas_iniciais.sql` e a aprovação integral do Hibernate `ddl-auto=validate`.
- **Rationale**: Como o ambiente de build local e testes unitários pode rodar sem acesso de rede ao PostgreSQL em nuvem (Supabase/Neon), testes unitários estruturais garantem cobertura objetiva e determinística em CI/local, enquanto o `spring-boot:run` valida o schema real em ambiente conectado.
- **Alternatives considered**:
  - *Usar H2 em memória para testes de schema*: H2 não reproduz fielmente tipos nativos do PostgreSQL como `BIGINT GENERATED ALWAYS AS IDENTITY`, `TEXT` vs `CLOB` e `NUMERIC(10,2)`, podendo gerar falsos positivos frente ao `ddl-auto=validate` no PostgreSQL real.
