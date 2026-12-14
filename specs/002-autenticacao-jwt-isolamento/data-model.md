# Modelo de Dados e Contratos Internos (Phase 1): Autenticação Stateless e Isolamento de Domínio

**Feature**: `002-autenticacao-jwt-isolamento` | **Data**: 2026-12-11 | **Plano**: [plan.md](./plan.md)

Este documento descreve as estruturas de dados, modelos de segurança, DTOs de API, propriedades de configuração e contratos de repositório com isolamento por proprietária adotados no card `[S2-01]`.

---

## 1. Reutilização do Schema Relacional Existente (`V1__criar_tabelas_iniciais.sql`)

Nenhuma alteração no banco de dados ou nova migration Flyway é necessária neste entregável. Todas as tabelas e chaves estrangeiras exigidas pelo isolamento já estão definidas em [V1__criar_tabelas_iniciais.sql](file:///c:/Users/leona/OneDrive/Desktop/JuJubas/backend/src/main/resources/db/migration/V1__criar_tabelas_iniciais.sql):

- `usuario` (`id`, `nome`, `email UNIQUE`, `senha_hash`, `criado_em`)
- `cliente` (`usuario_id NOT NULL` -> `usuario.id`, índice `idx_cliente_usuario`)
- `servico` (`usuario_id NOT NULL` -> `usuario.id`, índice `idx_servico_usuario`)
- `atendimento` (`usuario_id NOT NULL` -> `usuario.id`, `cliente_id NOT NULL`, índice `idx_atendimento_usuario`)
- `item_atendimento` (`atendimento_id NOT NULL` -> `atendimento.id`, propriedade herdada indiretamente via `atendimento.usuario_id`)
- `despesa` (`usuario_id NOT NULL` -> `usuario.id`, índice `idx_despesa_usuario`)

---

## 2. Entidade Persistente Reutilizada e Invariantes (`auth.entity`)

### `Usuario` (`com.br.lfp.jujubas.auth.entity.Usuario`)

| Campo | Tipo Java | Coluna SQL | Regras / Invariantes no Módulo `auth` |
|---|---|---|---|
| `id` | `Long` | `id` (`IDENTITY`) | Identificador único usado na claim `sub` do JWT e nas chaves `usuario_id` |
| `nome` | `String` | `nome` (`VARCHAR(150) NOT NULL`) | Obrigatório, `trim()` antes de persistir |
| `email` | `String` | `email` (`VARCHAR(150) NOT NULL UNIQUE`) | Normalizado (`trim().toLowerCase(Locale.ROOT)`) na entrada de login, cadastro e seed inicial |
| `senhaHash` | `String` | `senha_hash` (`VARCHAR(255) NOT NULL`) | Armazena exclusivamente hash `BCrypt`; nunca exposto em DTOs ou `toString()` |
| `criadoEm` | `LocalDateTime` | `criado_em` (`TIMESTAMP NOT NULL`) | Preenchido automaticamente no `@PrePersist` |

---

## 3. Modelos de Contexto de Segurança e Token JWT (`auth.security`)

### `AuthenticatedUserPrincipal`

Objeto imutável colocado no `SecurityContextHolder` após validação bem-sucedida do JWT e verificação de existência da conta:

| Campo | Tipo | Origem | Observação |
|---|---|---|---|
| `id` | `Long` | Claim `sub` do JWT (confirmado no banco) | Identificador confiável da cabeleireira autenticada |
| `email` | `String` | Registro `Usuario` / Claim `email` | E-mail normalizado |
| `nome` | `String` | Registro `Usuario` / Claim `nome` | Nome de exibição da profissional |

Implementa `Principal` (retornando `String.valueOf(id)` ou `email` de forma consistente) e é exposto aos demais módulos exclusivamente via `AuthenticatedUserProvider`.

### Estrutura de Claims do Token JWT (`HS256`)

| Claim | Tipo | Obrigatória | Valor / Regra |
|---|---|---|---|
| `sub` | `String` | Sim | `String.valueOf(usuario.getId())` |
| `email` | `String` | Sim | E-mail normalizado da cabeleireira |
| `nome` | `String` | Sim | Nome completo da cabeleireira |
| `iss` | `String` | Sim | `"jujubas-api"` |
| `iat` | `Instant` (NumericDate) | Sim | Instante UTC de emissão |
| `exp` | `Instant` (NumericDate) | Sim | `iat + jwt.expiration-ms` (padrão `86400000` ms / 24h) |

---

## 4. DTOs de Contrato HTTP (`auth.dto`)

Nenhum controller recebe ou retorna `@Entity Usuario` diretamente.

### `LoginRequest` (record)
- `email`: `@NotBlank`, `@Email`, `@Size(max = 150)`
- `senha`: `@NotBlank`, `@Size(max = 72)`

### `RegisterRequest` (record)
- `nome`: `@NotBlank`, `@Size(max = 150)`
- `email`: `@NotBlank`, `@Email`, `@Size(max = 150)`
- `senha`: `@NotBlank`, `@Size(min = 8, max = 72)`

### `AuthResponse` (record)
- `accessToken`: `String` (JWT assinado)
- `tokenType`: `String` (`"Bearer"`)
- `expiresInSeconds`: `long`
- `usuario`: `UsuarioProfileResponse`

### `UsuarioProfileResponse` (record)
- `id`: `Long`
- `nome`: `String`
- `email`: `String`
- `criadoEm`: `LocalDateTime`

### `ApiErrorResponse` (record)
- `timestamp`: `Instant`
- `status`: `int` (`400`, `401`, `403`, `404`, `409`)
- `error`: `String` (motivo HTTP legível)
- `message`: `String` (mensagem segura sem detalhes internos ou de existência de conta)
- `path`: `String`
- `fieldErrors`: `List<FieldValidationError>` (opcional; preenchido em erros `400` de Bean Validation)

---

## 5. Propriedades de Configuração por Variáveis de Ambiente (`auth.security` / `auth.service`)

| Classe `@ConfigurationProperties` | Prefixo | Variáveis de Ambiente | Regras de Validação |
|---|---|---|---|
| `JwtProperties` | `app.security.jwt` | `JWT_SECRET`, `JWT_EXPIRATION_MS` | `secret` obrigatório com `>= 32` bytes em UTF-8 (fail-fast no boot); `expirationMs` positivo (default `86400000`) |
| `CorsProperties` | `app.security.cors` | `CORS_ALLOWED_ORIGINS` | Lista separada por vírgulas; sem wildcard `*` aberto em produção |
| `AuthProperties` | `app.security.auth` | `AUTH_REGISTRATION_ENABLED`, `OPENAPI_PUBLIC` | `registrationEnabled` boolean (default `true`); `openapiPublic` boolean (default `false`) |
| `SeedUserProperties` | `app.security.seed` | `AUTH_INITIAL_NAME`, `AUTH_INITIAL_EMAIL`, `AUTH_INITIAL_PASSWORD` | Todos opcionais; provisionamento executa apenas quando todos os três estão não vazios |

---

## 6. Contratos de Repositório e Isolamento de Domínio (`repository` nos 5 módulos)

| Módulo | Repositório | Métodos Obrigatórios de Isolamento | Regra de Propriedade |
|---|---|---|---|
| `auth` | `UsuarioRepository` | `findByEmail(String email)`, `existsByEmail(String email)` | E-mail sempre consultado em formato normalizado (`trim().toLowerCase`) |
| `cliente` | `ClienteRepository` | `findAllByUsuarioId(Long usuarioId)`, `findByIdAndUsuarioId(Long id, Long usuarioId)`, `existsByIdAndUsuarioId(Long id, Long usuarioId)`, `deleteByIdAndUsuarioId(Long id, Long usuarioId)` | Toda operação filtra por `usuario.id` |
| `catalogo` | `ServicoRepository` | `findAllByUsuarioId(Long usuarioId)`, `findByIdAndUsuarioId(Long id, Long usuarioId)`, `existsByIdAndUsuarioId(Long id, Long usuarioId)`, `deleteByIdAndUsuarioId(Long id, Long usuarioId)` | Toda operação filtra por `usuario.id` |
| `agenda` | `AtendimentoRepository` | `findAllByUsuarioId(Long usuarioId)`, `findByIdAndUsuarioId(Long id, Long usuarioId)`, `existsByIdAndUsuarioId(Long id, Long usuarioId)`, `deleteByIdAndUsuarioId(Long id, Long usuarioId)` | Toda operação filtra por `usuario.id` |
| `agenda` | `ItemAtendimentoRepository` | `findAllByAtendimentoIdAndAtendimentoUsuarioId(Long atendimentoId, Long usuarioId)`, `findByIdAndAtendimentoUsuarioId(Long id, Long usuarioId)` | Isolamento indireto garantindo que `item.atendimento.usuario.id == usuarioId` |
| `financeiro` | `DespesaRepository` | `findAllByUsuarioId(Long usuarioId)`, `findByIdAndUsuarioId(Long id, Long usuarioId)`, `existsByIdAndUsuarioId(Long id, Long usuarioId)`, `deleteByIdAndUsuarioId(Long id, Long usuarioId)` | Toda operação filtra por `usuario.id` |

### Fluxo de Estado do Isolamento em Operações de Domínio

```text
Requisição com Authorization: Bearer <jwt>
   │
   ├─► JwtAuthenticationFilter
   │      ├── Token ausente/inválido/expirado/conta removida ──► 401 Unauthorized (ApiErrorResponse)
   │      └── Token válido + conta existente ──► SecurityContextHolder(AuthenticatedUserPrincipal)
   │
   └─► Camada de Negócio (Cliente / Catalogo / Agenda / Financeiro)
          ├── Listagem ──► authenticatedUserProvider.getCurrentUserId() ──► Repository.*ByUsuarioId(currentUserId)
          ├── Criação ──► ignora qualquer usuarioId externo ──► associa authenticatedUserProvider.getCurrentUserReference()
          └── Operação por ID (detalhar/editar/concluir/cancelar/excluir)
                 └── Repository.findByIdAndUsuarioId(id, currentUserId)
                        ├── Presente ──► executa operação
                        └── Ausente (não existe OU pertence a outra profissional) ──► 404 Not Found (DomainResourceNotFoundException)
```
