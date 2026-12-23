# Quickstart de Validação: Autenticação Stateless, JWT e Isolamento de Domínio

**Feature**: `002-autenticacao-jwt-isolamento` | **Data**: 2026-12-11 | **Plano**: [plan.md](./plan.md)

Este guia descreve os cenários executáveis para validar a autenticação stateless via JWT, a proteção padrão da API, a política de CORS configurada por ambiente e o isolamento estrito de domínio entre cabeleireiras após a implementação do card **[S2-01]**.

## Referências Normativas

- [Especificação da Feature](./spec.md)
- [Pesquisa Técnica](./research.md)
- [Modelo de Dados e Contratos Internos](./data-model.md)
- [Contrato OpenAPI de Autenticação](./contracts/auth-api.yaml)
- [Contrato Modular de Isolamento de Domínio](./contracts/domain-isolation-contract.md)

---

## Pré-requisitos

1. **Java 21+** disponível no `PATH`.
2. **Arquivo `backend/.env`** (não versionado, criado a partir de `backend/.env.example`) com as variáveis obrigatórias:
   - `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD` (PostgreSQL com a migration `V1__criar_tabelas_iniciais.sql` aplicada)
   - `JWT_SECRET` (segredo HMAC com no mínimo `32` bytes / `256` bits, nunca versionado)
   - `JWT_EXPIRATION_MS` (opcional; padrão `86400000` ms = 24 horas)
   - `CORS_ALLOWED_ORIGINS` (ex.: `http://localhost:5173,https://jujubas.vercel.app`)
   - `AUTH_REGISTRATION_ENABLED` (opcional; padrão `true` em ambiente local, `false` quando cadastro público estiver fechado)
   - `OPENAPI_PUBLIC` (opcional; padrão `false`, `true` apenas em ambiente local quando desejar acesso ao Swagger sem token)
   - `AUTH_INITIAL_NAME`, `AUTH_INITIAL_EMAIL`, `AUTH_INITIAL_PASSWORD` (opcionais; provisionamento inicial idempotente na inicialização)

---

## Cenário 1 — Suíte Automatizada (Unitária, Cadeia de Segurança, CORS e Isolamento Multi-Cabeleireira)

Executa os testes automatizados sem depender de segredos hardcoded no código e sem depender de sessão de servidor, validando:
- Emissão e validação de JWT (`HS256`), expiração exata, assinatura adulterada, token malformado e rejeição de segredo ausente/curto;
- Normalização e unicidade de e-mail, hash BCrypt, resposta uniforme `401` para login inválido e controle de habilitação do cadastro;
- Bloqueio `401` para requisições sem token, com token inválido/expirado ou com conta removida;
- Política `STATELESS` (zero `HttpSession`) e headers CORS para origens permitidas vs bloqueadas;
- Isolamento completo entre **Cabeleireira A** e **Cabeleireira B** sobre `Cliente`, `Servico`, `Atendimento` (com `ItemAtendimento`) e `Despesa`, incluindo atribuição automática de proprietária ignorando `usuarioId` externo e resposta `404` anti-enumeração em acessos cruzados por ID.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Compilação e execução concluídas com código de saída `0`, zero falhas e zero erros.

---

## Cenário 2 — Validação Fail-Fast de Segredo e Inicialização com PostgreSQL

Valida que a aplicação recusa subir de forma insegura quando `JWT_SECRET` está ausente/curto e inicializa normalmente quando todas as variáveis de ambiente exigidas estão presentes.

**Comandos** (a partir de `backend/`):

1. Subida sem `JWT_SECRET` (ou com menos de 32 bytes) deve falhar na inicialização com erro explícito de configuração.
2. Subida com `.env` completo:

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado Esperado**:
- Com `.env` válido, a aplicação inicia com sucesso (`Started JujubasApplication`), mantendo `spring.jpa.hibernate.ddl-auto=validate` aprovado contra a `V1__criar_tabelas_iniciais.sql`.
- Se `AUTH_INITIAL_NAME`, `AUTH_INITIAL_EMAIL` e `AUTH_INITIAL_PASSWORD` estiverem definidos, a conta inicial é criada apenas na primeira execução (idempotente em reinicializações).

---

## Cenário 3 — Verificação Ponta a Ponta HTTP (Autenticação, Proteção e CORS)

Com a aplicação em execução conforme o Cenário 2, validar os fluxos definidos em [auth-api.yaml](./contracts/auth-api.yaml):

1. **Cadastro / Login válido**: enviar `POST /auth/register` (se habilitado) ou autenticar via `POST /auth/login` com credenciais válidas → resposta `201`/`200` com `accessToken` JWT e `usuario` sem `senhaHash`.
2. **Login inválido uniforme**: enviar `POST /auth/login` com e-mail inexistente e depois com e-mail válido + senha errada → ambos retornam `401 Unauthorized` com a mesma mensagem genérica.
3. **Proteção padrão de rotas**: chamar `GET /auth/me` sem cabeçalho `Authorization`, com token malformado (`Bearer invalido`), com assinatura adulterada e com token expirado → todos retornam `401 Unauthorized`.
4. **Perfil autenticado**: chamar `GET /auth/me` com `Authorization: Bearer <accessToken>` → retorna `200 OK` com `id`, `nome`, `email` e `criadoEm`.
5. **CORS por ambiente**: enviar requisição `OPTIONS` com `Origin: http://localhost:5173` (presente em `CORS_ALLOWED_ORIGINS`) → retorna `Access-Control-Allow-Origin` correspondente e métodos/header `Authorization` liberados; enviar com `Origin: https://origem-nao-autorizada.example` → origem rejeitada sem liberação.

---

## Cenário 4 — Auditoria de Arquitetura Modular e Ausência de Segredos Versionados

Confirma a preservação dos cinco módulos em `backend/src/main/java/com/br/lfp/jujubas` e a ausência de segredos ou credenciais fixas no código-fonte.

**Comandos** (a partir da raiz do repositório):

```powershell
Get-ChildItem -Directory backend\src\main\java\com\br\lfp\jujubas | Select-Object Name
Get-Content backend\src\main\resources\application.properties
```

**Resultado Esperado**:
- Existem exatamente os cinco pacotes de domínio (`agenda`, `auth`, `catalogo`, `cliente`, `financeiro`) além de `JujubasApplication.java`, sem módulos paralelos.
- Todos os artefatos de segurança, filtro JWT, CORS, DTOs de autenticação e `AuthenticatedUserProvider` estão contidos em `auth`.
- `application.properties` referencia apenas placeholders de variáveis de ambiente (`${...}`) para banco, JWT, CORS e provisionamento, sem nenhum segredo ou senha literal.
