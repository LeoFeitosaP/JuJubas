# Quickstart de Validação: Bateria de Testes e Documentação da Semana 2

**Feature**: `005-validacao-testes-semana2` | **Card**: `[S2-04]` | **Data**: 2026-12-15 | **Plano**: [plan.md](./plan.md)

Este guia descreve os cenários executáveis para validar integralmente os entregáveis da Semana 2 (`auth`, `cliente` e `catalogo`) após a implementação do card **[S2-04]**.

## Referências Normativas

- [Especificação da Feature](./spec.md)
- [Pesquisa Técnica](./research.md)
- [Modelo de Dados e Contratos Técnicos](./data-model.md)
- [Contrato OpenAPI Consolidado da Semana 2](./contracts/semana2-validation-api.yaml)
- [Contrato da Coleção Postman/Insomnia](./contracts/postman-collection-contract.md)

---

## Pré-requisitos

1. **Java 21+** instalado e disponível no `PATH`.
2. **PostgreSQL** acessível para os cenários em runtime (com Flyway `V1`, `V2` e `V3`).
3. **Arquivo `backend/.env`** (não versionado) configurado a partir de `backend/.env.example`, contendo `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS` e `OPENAPI_PUBLIC`.
4. **Postman ou Insomnia** (opcional para execução da coleção versionada no Cenário 3).

---

## Cenário 1 — Bateria Automatizada de Testes (Integração, Contratos, Segurança e Erros)

Executa toda a suíte automatizada (`auth`, `cliente`, `catalogo`, `domain`), validando:
- Fluxos ponta a ponta da Semana 2 (login → `/auth/me` → CRUD de clientes → CRUD de serviços → isolamento A vs B);
- Controle de exposição do OpenAPI/Swagger UI sob `OPENAPI_PUBLIC=true` e `OPENAPI_PUBLIC=false`, mantendo rotas de negócio protegidas por JWT em ambos os modos;
- Tratamento global de exceções sem nenhum `500 Internal Server Error` (`400`, `401`, `403`, `404`, `405`, `409`, `415`);
- Contratos DTO limpos (sem expor entidades JPA, `senhaHash`, `usuario`, `ativo` ou stack traces).

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Execução concluída com código de saída `0`, 100% dos testes passando e zero erros `500` nos cenários testados.

---

## Cenário 2 — Documentação Interativa Swagger UI / OpenAPI com Bearer Auth

### 2A. Ambiente Local / Desenvolvimento (`OPENAPI_PUBLIC=true`)

1. Definir `OPENAPI_PUBLIC=true` no `backend/.env` local (ou variável de ambiente da sessão).
2. Iniciar a aplicação a partir de `backend/`:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
3. Acessar `http://localhost:8080/swagger-ui.html` no navegador.
4. Verificar os grupos **Auth**, **Clientes** e **Catálogo de Serviços** listados com contratos e respostas de erro padronizadas.
5. Executar `POST /auth/login` na interface com credenciais de teste válidas e copiar `accessToken`.
6. Clicar em **Authorize**, informar o token JWT no esquema `bearerAuth` e confirmar.
7. Executar `GET /auth/me`, `POST /clientes`, `GET /clientes`, `POST /servicos` e `GET /servicos` diretamente pelo Swagger UI.
8. Limpar a autorização no botão **Authorize** e tentar executar `GET /clientes` → retorno `401 Unauthorized`.

### 2B. Modo Restrito / Produção (`OPENAPI_PUBLIC=false`)

1. Definir `OPENAPI_PUBLIC=false` (padrão do `application.properties` e `.env.example`).
2. Reiniciar a aplicação e tentar acessar `/swagger-ui.html` e `/v3/api-docs` sem autenticação → acesso bloqueado (`401`/`404`, nunca expondo o catálogo da API nem liberando endpoints de negócio).

---

## Cenário 3 — Execução da Coleção Postman / Insomnia

1. Importar no Postman ou Insomnia:
   - Coleção: `backend/docs/postman/software-da-juju-semana2.postman_collection.json`
   - Ambiente (opcional, pois a coleção já traz todas as variáveis embutidas): `backend/docs/postman/software-da-juju-local.postman_environment.json`
2. Garantir o backend em execução local com `AUTH_REGISTRATION_ENABLED=true` (padrão do `backend/.env` local). Não é necessário cadastrar contas manualmente nem preencher variáveis: os dados sintéticos de teste já vêm preenchidos e os scripts de `prerequest` em `1.3` e `4.1` geram e-mails únicos automaticamente via `POST /auth/register`.
3. Executar sequencialmente as 4 pastas conforme [postman-collection-contract.md](./contracts/postman-collection-contract.md):
   - `01 - Auth`
   - `02 - Clientes`
   - `03 - Catálogo de Serviços`
   - `04 - Isolamento de Domínio`
4. **Resultado Esperado**: 100% das asserções aprovadas, variáveis `emailA`, `emailB`, `token`, `tokenA`, `tokenB`, `clienteId`, `clienteIdB`, `servicoId` e `servicoIdB` capturadas dinamicamente, bloqueio `404` em todos os acessos cruzados A↔B e zero respostas `500`.

---

## Cenário 4 — Auditoria de Tratamento Global de Erros (Zero `500`)

Com a aplicação em execução, validar que requisições malformadas ou inválidas nunca retornam `500 Internal Server Error` e sempre respondem com `ApiErrorResponse`:
- JSON malformado em `POST /clientes` ou `POST /servicos` → `400 Bad Request`
- ID não numérico em `GET /clientes/abc` ou `GET /servicos/abc` → `400 Bad Request`
- Método HTTP não suportado (ex.: `PATCH /clientes`) → `405 Method Not Allowed`
- `Content-Type: text/plain` em `POST /auth/login` → `415 Unsupported Media Type`
- Rota inexistente (ex.: `GET /rota-inexistente` com token válido) → `404 Not Found`

---

## Cenário 5 — Auditoria Modular e de Higiene de Segredos

Confirmar preservação integral da arquitetura modular e ausência de segredos versionados:

```powershell
Get-ChildItem -Directory backend\src\main\java\com\br\lfp\jujubas | Select-Object Name
Get-ChildItem -Directory backend\src\test\java\com\br\lfp\jujubas | Select-Object Name
```

**Resultado Esperado**:
- Pacotes principais preservados: `agenda`, `auth`, `catalogo`, `cliente`, `financeiro`.
- Pacotes de teste espelhados: `auth`, `catalogo`, `cliente`, `domain`.
- Nenhum segredo real, senha produtiva, JWT fixo ou string de conexão de produção presente em `backend/docs/postman/` ou `backend/src/test/`.
