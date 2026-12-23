# Quickstart de Validação: CRUD Completo do Catálogo de Serviços com Isolamento de Domínio

**Feature**: `004-crud-catalogo-servicos` | **Card**: `[S2-03]` | **Data**: 2026-12-15 | **Plano**: [plan.md](./plan.md)

Este guia descreve os cenários executáveis para validar o módulo `catalogo` (endpoints REST, validações monetárias/recorrência, filtros, exclusão lógica e isolamento estrito por cabeleireira) após a implementação do card **[S2-03]**.

## Referências Normativas

- [Especificação da Feature](./spec.md)
- [Pesquisa Técnica](./research.md)
- [Modelo de Dados e Contratos Internos](./data-model.md)
- [Contrato OpenAPI do Catálogo de Serviços](./contracts/servicos-api.yaml)

---

## Pré-requisitos

1. **Java 21+** disponível no `PATH`.
2. **Arquivo `backend/.env`** (não versionado) configurado conforme `backend/.env.example`, contendo `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS` e `CORS_ALLOWED_ORIGINS`.
3. **PostgreSQL** acessível para a validação em runtime com Flyway (`V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql` e `V3__adicionar_ativo_servico.sql`).

---

## Cenário 1 — Suíte Automatizada (Entidade, Service, Controller, Segurança e Isolamento Multi-Cabeleireira)

Executa toda a suíte automatizada (`auth`, `domain`, `cliente` e `catalogo`), validando:
- Mapeamento de `Servico.ativo`, fallback `@PrePersist`, `inativar()`, Bean Validation de `categoria`, `nomeVariacao`, `precoPadrao` (`BigDecimal`) e `diasRecorrencia`, e estrutura da migration `V3`;
- Regras de negócio no `ServicoService`: criação (com e sem `diasRecorrencia`, trim e escala monetária `BigDecimal` com 2 casas decimais), listagem ordenada por `categoria` e `nomeVariacao`, todas as combinações de filtros (`categoria` e `busca` isolados ou combinados), detalhamento, atualização (incluindo reajuste de preço e limpeza de `diasRecorrencia`) e inativação lógica (`ativo = false`);
- Endpoints REST em `ServicoController` com segurança real (`SecurityConfig` + `JwtService`), exigindo JWT válido (`401` quando ausente, adulterado ou expirado), retornando `400` com `ApiErrorResponse` para erros de Bean Validation, JSON malformado ou ID inválido no path;
- Isolamento estrito entre **Cabeleireira A** e **Cabeleireira B**:
  - Tentativa de enviar `usuarioId` externo no corpo da criação é ignorada;
  - `GET /servicos` (com ou sem `?categoria=` e `?busca=`) retorna estritamente serviços ativos da profissional autenticada;
  - `GET`, `PUT` e `DELETE /servicos/{id}` de registro da outra profissional (ou já inativado) retornam `404 Not Found` sem modificar o registro alheio.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Compilação e execução concluídas com código de saída `0`, zero falhas e zero erros.

---

## Cenário 2 — Validação de Migration Flyway `V3` e Inicialização com PostgreSQL

Valida que a nova migration `V3__adicionar_ativo_servico.sql` é aplicada corretamente pelo Flyway e que `spring.jpa.hibernate.ddl-auto=validate` aprova o mapeamento atualizado de `Servico`.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado Esperado**:
- Flyway aplica `V3__adicionar_ativo_servico.sql` (caso ainda não aplicada) criando a coluna `ativo` (`BOOLEAN NOT NULL DEFAULT TRUE`) na tabela `servico` e o índice `idx_servico_usuario_ativo`.
- Aplicação inicializa sem erros (`Started JujubasApplication`).

---

## Cenário 3 — Verificação Ponta a Ponta HTTP (`/servicos`)

Com a aplicação em execução conforme o Cenário 2, validar os fluxos descritos em [servicos-api.yaml](./contracts/servicos-api.yaml):

1. **Autenticar duas contas independentes**: obter `tokenA` (Cabeleireira A) e `tokenB` (Cabeleireira B) via `/auth/register` ou `/auth/login`.
2. **Proteção sem credencial**: chamar `GET /servicos` e `POST /servicos` sem cabeçalho `Authorization` → retorno `401 Unauthorized`.
3. **Criação e atribuição automática de proprietária**: chamar `POST /servicos` com `tokenA` enviando `categoria`, `nomeVariacao`, `precoPadrao` e `diasRecorrencia` (e opcionalmente tentar incluir um `usuarioId` de B no JSON) → retorno `201 Created` com header `Location: /servicos/{id}` e `ServicoResponse` sem `usuarioId`; repetir omitindo `diasRecorrencia` e com `precoPadrao: 0.00`.
4. **Validação de entrada**: enviar `POST /servicos` com `categoria` em branco, `nomeVariacao` vazio, `precoPadrao` negativo ou com 3 casas decimais, ou `diasRecorrencia: 0` → retorno `400 Bad Request` com `fieldErrors` padronizado em `ApiErrorResponse`.
5. **Listagem e filtros por categoria / nome-variação**:
   - `GET /servicos` com `tokenA` → retorna apenas serviços ativos de A ordenados por `categoria` e `nomeVariacao`;
   - `GET /servicos?categoria=coloração` → filtra pela categoria (case-insensitive) apenas no domínio de A;
   - `GET /servicos?busca=raiz` → filtra por trecho de `nomeVariacao` apenas no domínio de A;
   - `GET /servicos?categoria=corte&busca=tratamento` → aplica ambos os filtros combinados;
   - `GET /servicos` com `tokenB` → lista vazia (ou apenas serviços de B), sem vazar serviços de A.
6. **Detalhamento e atualização**:
   - `GET /servicos/{idDeA}` com `tokenA` → `200 OK`;
   - `PUT /servicos/{idDeA}` com `tokenA` reajustando `precoPadrao` e enviando `diasRecorrencia: null` → `200 OK` com dados atualizados (preservando eventual `preco_praticado` em atendimentos históricos já gravados).
7. **Isolamento cruzado (anti-enumeração)**:
   - `GET /servicos/{idDeA}`, `PUT /servicos/{idDeA}` e `DELETE /servicos/{idDeA}` usando `tokenB` → todos retornam `404 Not Found` com `ApiErrorResponse`, e o serviço de A permanece íntegro.
8. **Exclusão lógica (soft delete) e preservação de histórico**:
   - `DELETE /servicos/{idDeA}` com `tokenA` → `204 No Content`;
   - `GET /servicos` não exibe mais o serviço inativado;
   - `GET /servicos/{idDeA}`, `PUT /servicos/{idDeA}` e novo `DELETE /servicos/{idDeA}` retornam `404 Not Found`;
   - Eventuais registros vinculados na tabela `item_atendimento` permanecem preservados no banco.

---

## Cenário 4 — Auditoria de Arquitetura Modular

Confirma que todos os novos artefatos Java pertencem estritamente ao módulo `catalogo` e que a estrutura de cinco pacotes de domínio permanece inalterada.

**Comando** (a partir da raiz do repositório):

```powershell
Get-ChildItem -Directory backend\src\main\java\com\br\lfp\jujubas | Select-Object Name
Get-ChildItem -Recurse -File backend\src\main\java\com\br\lfp\jujubas\catalogo | Select-Object FullName
```

**Resultado Esperado**:
- Pacotes raiz preservados: `agenda`, `auth`, `catalogo`, `cliente`, `financeiro`.
- Todos os novos arquivos de produção (`dto`, `exception`, `service`, `controller`, além de `entity/Servico.java` e `repository/ServicoRepository.java`) residem exclusivamente sob `com/br/lfp/jujubas/catalogo/`.
- Nenhum arquivo do pacote `auth` precisa ser modificado ou duplicado.
