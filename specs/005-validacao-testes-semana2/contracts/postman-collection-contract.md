# Contrato da Coleção Versionada Postman/Insomnia (Semana 2)

**Feature**: `005-validacao-testes-semana2` | **Card**: `[S2-04]` | **Data**: 2026-12-21  
**Artefatos Alvo**:
- `backend/docs/postman/software-da-juju-semana2.postman_collection.json` (Postman Collection v2.1 — compatível com Postman e Insomnia, com variáveis embutidas na raiz)
- `backend/docs/postman/software-da-juju-local.postman_environment.json` (Ambiente local com dados sintéticos de teste `@salao.local`, sem segredos reais)

---

## 1. Regras Obrigatórias de Segurança e Parametrização

1. **Zero credenciais ou segredos reais**: nenhuma senha produtiva, token JWT fixo, `JWT_SECRET` ou string de conexão de produção pode existir nos JSONs versionados; apenas dados sintéticos locais (`@salao.local`) são utilizados para permitir execução imediata.
2. **Parametrização integral com duplo escopo**: todas as URLs, credenciais de teste, tokens e IDs encadeados usam variáveis `{{...}}` declaradas tanto no nível da coleção (`variable`) quanto no arquivo de ambiente. Os scripts gravam em `pm.collectionVariables` e `pm.environment` (de forma defensiva) e leem via `pm.variables.get(...)` com fallback.
3. **Validação de ausência de `500`**: todo script `pm.test` verifica explicitamente `pm.expect(pm.response.code).to.be.below(500)` além do status HTTP exato esperado.
4. **Reexecução limpa**: os scripts de `prerequest` em `1.3` e `4.1` geram e-mails únicos com `Date.now()` (`juju.<ts>@salao.local` e `carla.<ts>@salao.local`), evitando conflitos `409` em execuções repetidas.

---

## 2. Estrutura de Pastas e Cenários da Coleção

### Pasta `01 - Auth`

| # | Requisição | Método & Rota | Auth | Status Esperado | Scripts / Variáveis |
|---|---|---|---|---|---|
| 1.1 | Acesso protegido sem token | `GET {{baseUrl}}/auth/me` | `noauth` | `401` | Valida `ApiErrorResponse` sem `trace` |
| 1.2 | Acesso protegido com token inválido | `GET {{baseUrl}}/auth/me` | Bearer `token.invalido.000` | `401` | Valida `ApiErrorResponse` sem `trace` |
| 1.3 | Cadastrar Cabeleireira A | `POST {{baseUrl}}/auth/register` | `noauth` (`{{nomeA}}`, `{{emailA}}`, `{{senhaA}}`) | `201` | Pre-request gera `emailA` único; captura `token` e `tokenA`; valida ausência de `senhaHash` |
| 1.4 | Cadastrar e-mail duplicado | `POST {{baseUrl}}/auth/register` | `noauth` (reutiliza `{{emailA}}`) | `409` | Valida `ApiErrorResponse` |
| 1.5 | Cadastrar com payload inválido | `POST {{baseUrl}}/auth/register` | `noauth` | `400` | Valida `fieldErrors` em `ApiErrorResponse` |
| 1.6 | Login com credenciais inválidas | `POST {{baseUrl}}/auth/login` | `noauth` | `401` | Valida mensagem uniforme sem vazar motivo |
| 1.7 | Login Cabeleireira A (válido) | `POST {{baseUrl}}/auth/login` | `noauth` (`{{emailA}}`, `{{senhaA}}`) | `200` | Atualiza `token` e `tokenA`; valida ausência de `senhaHash` |
| 1.8 | Consultar perfil autenticado (`/auth/me`) | `GET {{baseUrl}}/auth/me` | Bearer `{{token}}` | `200` | Valida `email == emailA`, `nome == nomeA` e ausência de `senhaHash` |

### Pasta `02 - Clientes`

| # | Requisição | Método & Rota | Auth | Status Esperado | Scripts / Variáveis |
|---|---|---|---|---|---|
| 2.1 | Criar cliente | `POST {{baseUrl}}/clientes` | Bearer `{{token}}` | `201` | Captura `clienteId`; valida ausência de `usuario`/`usuarioId`/`ativo` |
| 2.2 | Criar cliente (payload inválido) | `POST {{baseUrl}}/clientes` | Bearer `{{token}}` | `400` | Valida `fieldErrors` em `ApiErrorResponse` |
| 2.3 | Listar todas as clientes ativas | `GET {{baseUrl}}/clientes` | Bearer `{{token}}` | `200` | Verifica array contendo `clienteId` |
| 2.4 | Buscar clientes por nome | `GET {{baseUrl}}/clientes?busca=Mariana` | Bearer `{{token}}` | `200` | Verifica presença de `clienteId` |
| 2.5 | Buscar clientes por telefone | `GET {{baseUrl}}/clientes?busca=98888` | Bearer `{{token}}` | `200` | Verifica presença de `clienteId` |
| 2.6 | Detalhar cliente por ID | `GET {{baseUrl}}/clientes/{{clienteId}}` | Bearer `{{token}}` | `200` | Valida `id == clienteId` |
| 2.7 | Detalhar cliente ID inexistente | `GET {{baseUrl}}/clientes/999999` | Bearer `{{token}}` | `404` | Valida `ApiErrorResponse` |
| 2.8 | Atualizar cliente | `PUT {{baseUrl}}/clientes/{{clienteId}}` | Bearer `{{token}}` | `200` | Valida `nome` e `telefone` atualizados |
| 2.9 | Inativar cliente logicamente | `DELETE {{baseUrl}}/clientes/{{clienteId}}` | Bearer `{{token}}` | `204` | Valida resposta sem erro |
| 2.10 | Confirmar ocultação pós-inativação | `GET {{baseUrl}}/clientes/{{clienteId}}` | Bearer `{{token}}` | `404` | Confirma remoção da listagem/detalhe ativo |

### Pasta `03 - Catálogo de Serviços`

| # | Requisição | Método & Rota | Auth | Status Esperado | Scripts / Variáveis |
|---|---|---|---|---|---|
| 3.1 | Cadastrar serviço com variação e recorrência | `POST {{baseUrl}}/servicos` | Bearer `{{token}}` | `201` | Captura `servicoId`; valida `categoria`, `nomeVariacao`, `precoPadrao`, `diasRecorrencia` |
| 3.2 | Cadastrar segundo serviço sem recorrência | `POST {{baseUrl}}/servicos` | Bearer `{{token}}` | `201` | Cria segundo registro (`Corte` / `Feminino Camadas`) para filtros |
| 3.3 | Cadastrar serviço (payload inválido) | `POST {{baseUrl}}/servicos` | Bearer `{{token}}` | `400` | Valida `fieldErrors` |
| 3.4 | Listar todos os serviços ativos | `GET {{baseUrl}}/servicos` | Bearer `{{token}}` | `200` | Verifica ao menos 2 itens e presença de `servicoId` |
| 3.5 | Filtrar serviços por categoria | `GET {{baseUrl}}/servicos?categoria=Mechas` | Bearer `{{token}}` | `200` | Verifica todos os itens na categoria `Mechas` |
| 3.6 | Filtrar serviços por busca | `GET {{baseUrl}}/servicos?busca=Camadas` | Bearer `{{token}}` | `200` | Verifica correspondência ao termo `Camadas` |
| 3.7 | Filtrar por categoria e busca | `GET {{baseUrl}}/servicos?categoria=Mechas&busca=Todo` | Bearer `{{token}}` | `200` | Verifica presença de `servicoId` |
| 3.8 | Detalhar serviço por ID | `GET {{baseUrl}}/servicos/{{servicoId}}` | Bearer `{{token}}` | `200` | Valida `id == servicoId` |
| 3.9 | Detalhar serviço ID inexistente | `GET {{baseUrl}}/servicos/999999` | Bearer `{{token}}` | `404` | Valida `ApiErrorResponse` |
| 3.10 | Atualizar serviço | `PUT {{baseUrl}}/servicos/{{servicoId}}` | Bearer `{{token}}` | `200` | Valida preço (`450`) e `diasRecorrencia` (`150`) |
| 3.11 | Inativar serviço logicamente | `DELETE {{baseUrl}}/servicos/{{servicoId}}` | Bearer `{{token}}` | `204` | Valida resposta sem erro |
| 3.12 | Confirmar ocultação pós-inativação | `GET {{baseUrl}}/servicos/{{servicoId}}` | Bearer `{{token}}` | `404` | Confirma inativação lógica |

### Pasta `04 - Isolamento de Domínio (Cabeleireira A vs Cabeleireira B)`

| # | Requisição | Método & Rota | Auth | Status Esperado | Scripts / Variáveis |
|---|---|---|---|---|---|
| 4.1 | Cadastrar Cabeleireira B | `POST {{baseUrl}}/auth/register` | `noauth` (`{{nomeB}}`, `{{emailB}}`, `{{senhaB}}`) | `201` | Pre-request gera `emailB` único; captura `tokenB` |
| 4.2 | Login Cabeleireira B | `POST {{baseUrl}}/auth/login` | `noauth` (`{{emailB}}`, `{{senhaB}}`) | `200` | Atualiza `tokenB` |
| 4.3 | B cria cliente exclusiva | `POST {{baseUrl}}/clientes` | Bearer `{{tokenB}}` | `201` | Captura `clienteIdB` |
| 4.4 | B cria serviço exclusivo | `POST {{baseUrl}}/servicos` | Bearer `{{tokenB}}` | `201` | Captura `servicoIdB` |
| 4.5 | A lista clientes (não vê `clienteIdB`) | `GET {{baseUrl}}/clientes` | Bearer `{{tokenA}}` | `200` | Garante ausência de `clienteIdB` na lista |
| 4.6a–4.6c | A tenta detalhar/editar/inativar `clienteIdB` | `GET`/`PUT`/`DELETE {{baseUrl}}/clientes/{{clienteIdB}}` | Bearer `{{tokenA}}` | `404` (em todas) | Valida bloqueio anti-enumeração |
| 4.7 | A lista serviços (não vê `servicoIdB`) | `GET {{baseUrl}}/servicos` | Bearer `{{tokenA}}` | `200` | Garante ausência de `servicoIdB` na lista |
| 4.8a–4.8c | A tenta detalhar/editar/inativar `servicoIdB` | `GET`/`PUT`/`DELETE {{baseUrl}}/servicos/{{servicoIdB}}` | Bearer `{{tokenA}}` | `404` (em todas) | Valida bloqueio anti-enumeração |
| 4.9a–4.9b | B confirma registros intactos | `GET /clientes/{{clienteIdB}}` e `GET /servicos/{{servicoIdB}}` | Bearer `{{tokenB}}` | `200` | Garante integridade dos dados de B |
