# Quickstart de Validação: Entidades de Domínio

**Feature**: `001-entidades-dominio` | **Data**: 2026-12-11 | **Plano**: [plan.md](./plan.md) | **Modelo**: [data-model.md](./data-model.md)

Este guia descreve os cenários executáveis para comprovar que as entidades JPA, o enum `StatusAtendimento`, as propriedades de validação e a migration Flyway V1 funcionam ponta a ponta após a implementação.

---

## Pré-requisitos

1. **Java 21+** instalado e disponível no `PATH`.
2. **Arquivo `.env`** na pasta `backend/` (não versionado) com acesso a um banco **PostgreSQL** válido:
   - `DATABASE_URL` (ex.: `jdbc:postgresql://localhost:5432/jujubas`)
   - `DATABASE_USER`
   - `DATABASE_PASSWORD`
3. Referências normativas consultadas antes da verificação:
   - [Especificação da Feature](./spec.md)
   - [Pesquisa Técnica](./research.md)
   - [Modelo de Dados](./data-model.md)

---

## Cenário 1 — Compilação e Testes Unitários de Mapeamento e Validação

Valida compilação Java 21 + Lombok e execução dos testes unitários estruturais (metadados `@Entity`/`@Table`/`@Column`, `FetchType.LAZY` em todos os `@ManyToOne`, precisão `(10, 2)` em campos `BigDecimal`, `columnDefinition = "TEXT"`, composição bidirecional `Atendimento` ↔ `ItemAtendimento`, `@PrePersist` e Jakarta Bean Validation), sem depender de banco de dados externo.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Compilação (`compile` e `testCompile`) concluída com código de saída `0`.
- Todos os testes de unidade de domínio executados com `0` falhas e `0` erros.

---

## Cenário 2 — Execução da Migration Flyway V1 e Validação Estrutural (`ddl-auto=validate`)

Valida que o Flyway localiza e aplica `V1__criar_tabelas_iniciais.sql` em um banco PostgreSQL limpo (ou já migrado pela V1 corrigida) e que o Hibernate aprova integralmente o mapeamento das 6 entidades com `spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado Esperado**:
- O log do Flyway confirma a aplicação (ou validação) da migration `V1__criar_tabelas_iniciais.sql` sem erros de sintaxe SQL.
- O Hibernate inicializa sem lançar `SchemaManagementException`, validando as tabelas `usuario`, `cliente`, `servico`, `atendimento`, `item_atendimento` e `despesa`.
- Nenhum aviso de *Open Session in View* (`spring.jpa.open-in-view`) é emitido durante a inicialização.
- A aplicação alcança `Started JujubasApplication` com sucesso.

---

## Cenário 3 — Verificação de Limite de Escopo (Definition of Done)

Confirma que a entrega respeitou estritamente o recorte dos cards `[S1-03]`, `[S1-04]` e `[S1-05]` (FR-015 / SC-006):

**Comando** (a partir da raiz do repositório):

```powershell
Get-ChildItem -Recurse backend\src\main\java\com\br\lfp\jujubas -File | Select-Object FullName
Select-String -Path backend\src\main\java\com\br\lfp\jujubas\**\*.java -Pattern "@ManyToOne"
```

**Resultado Esperado**:
- Existem apenas `JujubasApplication.java`, as 6 classes de entidade (`Usuario`, `Cliente`, `Servico`, `Atendimento`, `ItemAtendimento`, `Despesa`) e o enum `StatusAtendimento` nos respectivos pacotes (`auth`, `cliente`, `catalogo`, `agenda`, `financeiro`).
- Zero classes com sufixo ou estereótipo de `Controller`, `Service` ou `Repository`.
- 100% das declarações `@ManyToOne` configuram explicitamente `fetch = FetchType.LAZY`.
