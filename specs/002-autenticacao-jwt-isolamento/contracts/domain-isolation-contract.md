# Contrato Modular de Isolamento de Domínio (`auth` ↔ Módulos de Negócio)

**Feature**: `002-autenticacao-jwt-isolamento` | **Card**: `[S2-01]`

Este contrato define como os módulos de negócio (`cliente`, `catalogo`, `agenda`, `financeiro`) devem consumir os componentes públicos do módulo `auth` e os repositórios com escopo por proprietária para garantir isolamento estrito entre cabeleireiras.

---

## 1. API Interna Fornecida pelo Módulo `auth`

### `AuthenticatedUserProvider` (`com.br.lfp.jujubas.auth.security`)

| Método | Retorno | Contrato |
|---|---|---|
| `getCurrentUser()` | `AuthenticatedUserPrincipal` | Obtém o principal autenticado diretamente do `SecurityContextHolder`; lança `AuthenticationCredentialsNotFoundException` (`401`) se não houver usuário autenticado válido. |
| `getCurrentUserId()` | `Long` | Retorna exclusivamente o `id` da cabeleireira autenticada extraído do JWT validado. **Nunca** aceita IDs externos da requisição. |
| `getCurrentUserReference()` | `Usuario` | Retorna referência gerenciada JPA (`UsuarioRepository.getReferenceById(getCurrentUserId())`) para associação em novas entidades sem consulta `SELECT` adicional desnecessária. |

### `DomainOwnershipGuard` (`com.br.lfp.jujubas.auth.security`)

| Método | Contrato | Comportamento em Violação |
|---|---|---|
| `assertOwnedByCurrentUser(Long ownerUserId, String resourceName)` | Valida que `ownerUserId != null` e `ownerUserId.equals(authenticatedUserProvider.getCurrentUserId())`. | Lança `DomainResourceNotFoundException` mapeada para **HTTP `404 Not Found`** (anti-enumeração). |
| `requireOwned(Optional<T> resource, String resourceName)` | Desempacota o resultado de uma query já filtrada por `usuarioId` (`findByIdAndUsuarioId`). | Lança `DomainResourceNotFoundException` (**HTTP `404 Not Found`**) quando ausente (seja inexistente ou pertencente a outra profissional). |

---

## 2. Regras Obrigatórias para os Módulos `cliente`, `catalogo`, `agenda` e `financeiro`

1. **Listagens e Consultas**:
   - Todo método de consulta em `Service` deve obter `Long usuarioId = authenticatedUserProvider.getCurrentUserId()` e consultar exclusivamente métodos filtrados por `usuarioId` (`findAllByUsuarioId`, etc.).
   - Para `ItemAtendimento`, utilizar `ItemAtendimentoRepository.findAllByAtendimentoIdAndAtendimentoUsuarioId(atendimentoId, usuarioId)` ou verificar primeiro a posse do `Atendimento` pai via `AtendimentoRepository.findByIdAndUsuarioId`.

2. **Criação de Novos Registros**:
   - DTOs de entrada de criação não devem exigir `usuarioId` do cliente; caso algum campo ou query param tente informar outro ID de profissional, ele deve ser **completamente ignorado**.
   - A nova entidade deve receber `usuario = authenticatedUserProvider.getCurrentUserReference()`.
   - Ao criar `Atendimento` referenciando `clienteId` ou `servicoId`, ambos devem ser resolvidos com `findByIdAndUsuarioId(..., currentUserId)` para impedir vínculo cruzado com cliente ou serviço de outra cabeleireira (`404 Not Found` se pertencerem a outra profissional).

3. **Operações por Identificador (`detalhar`, `atualizar`, `concluir`, `cancelar`, `excluir`)**:
   - Buscar obrigatoriamente por `(id, authenticatedUserProvider.getCurrentUserId())` via `DomainOwnershipGuard.requireOwned(...)`.
   - Em qualquer acesso a ID pertencente a outra cabeleireira, retornar **HTTP `404 Not Found`** com corpo `ApiErrorResponse` padronizado, garantindo zero vazamento de existência de recursos alheios e zero modificação de estado.
