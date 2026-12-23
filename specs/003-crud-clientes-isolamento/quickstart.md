# Quickstart de Validação: CRUD Completo de Clientes com Isolamento de Domínio

**Feature**: `003-crud-clientes-isolamento` | **Card**: `[S2-02]` | **Data**: 2026-12-14 | **Plano**: [plan.md](./plan.md)

Este guia descreve os cenários executáveis para validar o módulo `cliente` (endpoints REST, validações, exclusão lógica e isolamento estrito por cabeleireira) após a implementação do card **[S2-02]**.

## Referências Normativas

- [Especificação da Feature](./spec.md)
- [Pesquisa Técnica](./research.md)
- [Modelo de Dados e Contratos Internos](./data-model.md)
- [Contrato OpenAPI de Clientes](./contracts/clientes-api.yaml)

---

## Pré-requisitos

1. **Java 21+** disponível no `PATH`.
2. **Arquivo `backend/.env`** (não versionado) configurado conforme `backend/.env.example`, contendo `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS` e `CORS_ALLOWED_ORIGINS`.
3. **PostgreSQL** acessível para a validação em runtime com Flyway (`V1__criar_tabelas_iniciais.sql` e `V2__adicionar_ativo_cliente.sql`).

---

## Cenário 1 — Suíte Automatizada (Entidade, Service, Controller, Segurança e Isolamento Multi-Cabeleireira)

Executa toda a suíte automatizada (`auth`, `domain` e `cliente`), validando:
- Mapeamento de `Cliente.ativo`, fallback `@PrePersist`, `inativar()` e estrutura da migration `V2`;
- Regras de negócio no `ClienteService`: criação (com e sem opcionais, trim/normalização), listagem ordenada alfabeticamente, busca case-insensitive por nome ou telefone, detalhamento, atualização e inativação lógica (`ativo = false`);
- Endpoints REST em `ClienteController` com segurança real (`SecurityConfig` + `JwtService`), exigindo JWT válido (`401` quando ausente, adulterado ou expirado), retornando `400` com `ApiErrorResponse` para erros de Bean Validation, JSON malformado ou ID inválido no path;
- Isolamento estrito entre **Cabeleireira A** e **Cabeleireira B**:
  - Tentativa de enviar `usuarioId` externo no corpo da criação é ignorada;
  - `GET /clientes` e `GET /clientes?busca=...` retornam estritamente clientes ativas da profissional autenticada;
  - `GET`, `PUT` e `DELETE /clientes/{id}` de registro da outra profissional (ou já inativado) retornam `404 Not Found` sem modificar o registro alheio.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Compilação e execução concluídas com código de saída `0`, zero falhas e zero erros.

---

## Cenário 2 — Validação de Migration Flyway `V2` e Inicialização com PostgreSQL

Valida que a nova migration `V2__adicionar_ativo_cliente.sql` é aplicada corretamente pelo Flyway e que `spring.jpa.hibernate.ddl-auto=validate` aprova o mapeamento atualizado de `Cliente`.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado Esperado**:
- Flyway aplica `V2__adicionar_ativo_cliente.sql` (caso ainda não aplicada) criando a coluna `ativo` (`BOOLEAN NOT NULL DEFAULT TRUE`) e o índice `idx_cliente_usuario_ativo`.
- Aplicação inicializa sem erros (`Started JujubasApplication`).

---

## Cenário 3 — Verificação Ponta a Ponta HTTP (`/clientes`)

Com a aplicação em execução conforme o Cenário 2, validar os fluxos descritos em [clientes-api.yaml](./contracts/clientes-api.yaml):

1. **Autenticar duas contas independentes**: obter `tokenA` (Cabeleireira A) e `tokenB` (Cabeleireira B) via `/auth/register` ou `/auth/login`.
2. **Proteção sem credencial**: chamar `GET /clientes` e `POST /clientes` sem cabeçalho `Authorization` → retorno `401 Unauthorized`.
3. **Criação e atribuição automática de proprietária**: chamar `POST /clientes` com `tokenA` enviando apenas `nome` e `telefone` (e opcionalmente tentar incluir um `usuarioId` de B no JSON) → retorno `201 Created` com header `Location: /clientes/{id}` e `ClienteResponse` sem `usuarioId`; repetir com todos os campos (`dataNascimento`, `observacoesGerais`).
4. **Validação de entrada**: enviar `POST /clientes` com `nome` em branco, `telefone` vazio ou `dataNascimento` futura → retorno `400 Bad Request` com `fieldErrors` padronizado em `ApiErrorResponse`.
5. **Listagem e busca rápida**:
   - `GET /clientes` com `tokenA` → retorna apenas clientes ativas de A em ordem alfabética;
   - `GET /clientes?busca=maria` e `GET /clientes?busca=9999` → filtram por nome ou telefone (case-insensitive) apenas dentro do domínio de A;
   - `GET /clientes` com `tokenB` → lista vazia (ou apenas clientes de B), sem vazar clientes de A.
6. **Detalhamento e atualização**:
   - `GET /clientes/{idDeA}` com `tokenA` → `200 OK`;
   - `PUT /clientes/{idDeA}` com `tokenA` alterando dados (e limpando opcionais como `null`) → `200 OK` com dados atualizados.
7. **Isolamento cruzado (anti-enumeração)**:
   - `GET /clientes/{idDeA}`, `PUT /clientes/{idDeA}` e `DELETE /clientes/{idDeA}` usando `tokenB` → todos retornam `404 Not Found` com `ApiErrorResponse`, e a cliente de A permanece íntegra.
8. **Exclusão lógica (soft delete) e preservação de histórico**:
   - `DELETE /clientes/{idDeA}` com `tokenA` → `204 No Content`;
   - `GET /clientes` não exibe mais a cliente inativada;
   - `GET /clientes/{idDeA}`, `PUT /clientes/{idDeA}` e novo `DELETE /clientes/{idDeA}` retornam `404 Not Found`;
   - Eventuais registros vinculados na tabela `atendimento` permanecem preservados no banco.

---

## Cenário 4 — Auditoria de Arquitetura Modular

Confirma que todos os novos artefatos Java pertencem estritamente ao módulo `cliente` e que a estrutura de cinco pacotes de domínio permanece inalterada.

**Comando** (a partir da raiz do repositório):

```powershell
Get-ChildItem -Directory backend\src\main\java\com\br\lfp\jujubas | Select-Object Name
Get-ChildItem -Recurse -File backend\src\main\java\com\br\lfp\jujubas\cliente | Select-Object FullName
```

**Resultado Esperado**:
- Pacotes raiz preservados: `agenda`, `auth`, `catalogo`, `cliente`, `financeiro`.
- Todos os novos arquivos de produção (`dto`, `exception`, `service`, `controller`, além de `entity/Cliente.java` e `repository/ClienteRepository.java`) residem exclusivamente sob `com/br/lfp/jujubas/cliente/`.
- Nenhum arquivo do pacote `auth` precisa ser modificado ou duplicado.
