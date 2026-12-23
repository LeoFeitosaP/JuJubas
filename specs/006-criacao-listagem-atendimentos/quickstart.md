# Quickstart de Validação: Criação e Listagem de Atendimentos na Agenda com Isolamento de Domínio

**Feature**: `006-criacao-listagem-atendimentos` | **Card**: `[S3-01]` | **Data**: 2026-12-21 | **Plano**: [plan.md](./plan.md)

Este guia descreve os cenários executáveis para validar o módulo `agenda` (`POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}`), suas validações, filtros por data/período e isolamento estrito entre cabeleireiras após a implementação do card **[S3-01]**.

## Referências Normativas

- [Especificação da Feature](./spec.md)
- [Pesquisa Técnica](./research.md)
- [Modelo de Dados e Contratos Internos](./data-model.md)
- [Contrato OpenAPI da Agenda](./contracts/atendimentos-api.yaml)

---

## Pré-requisitos

1. **Java 21+** disponível no `PATH`.
2. **Arquivo `backend/.env`** (não versionado) configurado conforme `backend/.env.example`, contendo `DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION_MS` e `CORS_ALLOWED_ORIGINS`.
3. **PostgreSQL** acessível com as migrations `V1__criar_tabelas_iniciais.sql`, `V2__adicionar_ativo_cliente.sql` e `V3__adicionar_ativo_servico.sql` aplicadas (nenhuma nova migration é adicionada neste card).

---

## Cenário 1 — Suíte Automatizada (Service, Controller, Segurança, Contratos e Isolamento)

Executa toda a suíte automatizada (`auth`, `domain`, `cliente`, `catalogo` e `agenda`), comprovando:
- Criação atômica com situação inicial obrigatória `AGENDADO`, cópia de `precoPadrao` para `precoPraticado` e soma exata em `valorTotal` (incluindo múltiplos serviços e serviço repetido);
- Validações de entrada (`clienteId`, `dataHora`, `servicos` não vazio e sem elementos nulos) e filtros (`data`, `inicio`/`fim`, exclusividade mútua, intervalo completo e `inicio <= fim`);
- Contratos JSON em `camelCase` sem expor entidades JPA nem `usuarioId`, e respostas padronizadas `ApiErrorResponse` (`400`, `401`, `404`) com zero `500 Internal Server Error`;
- Isolamento estrito entre **Cabeleireira A** e **Cabeleireira B** com JWT real: bloqueio de agendamento usando cliente ou serviço alheio (inclusive misturado com serviços próprios) e bloqueio de leitura cruzada com `404 Not Found` anti-enumeração;
- Preservação de leitura histórica de atendimentos já criados mesmo após inativação lógica posterior de cliente ou serviço.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd test
```

**Resultado Esperado**:
- Compilação e execução concluídas com código de saída `0`, zero falhas e zero erros.

---

## Cenário 2 — Inicialização com PostgreSQL, Flyway e `ddl-auto=validate`

Confirma que a aplicação inicializa normalmente contra o PostgreSQL mantendo `spring.jpa.hibernate.ddl-auto=validate` e `spring.jpa.open-in-view=false`, e que as consultas JPQL com `JOIN FETCH` e intervalo semiaberto são validadas pelo Hibernate.

**Comando** (a partir de `backend/`):

```powershell
.\mvnw.cmd spring-boot:run
```

**Resultado Esperado**:
- Migrations `V1`..`V3` validadas pelo Flyway sem pendências.
- Aplicação inicializada sem erros (`Started JujubasApplication`).

---

## Cenário 3 — Verificação Ponta a Ponta HTTP (`/atendimentos` e `/atendimentos/{id}`)

Com a aplicação em execução conforme o Cenário 2, validar os fluxos especificados em [atendimentos-api.yaml](./contracts/atendimentos-api.yaml):

1. **Preparar duas contas independentes**: autenticar **Cabeleireira A** (`tokenA`) e **Cabeleireira B** (`tokenB`), cadastrar ao menos uma cliente ativa e dois serviços ativos para A, e uma cliente ativa e um serviço ativo para B.
2. **Proteção sem credencial**: chamar `POST /atendimentos`, `GET /atendimentos` e `GET /atendimentos/{id}` sem cabeçalho `Authorization` → retorno `401 Unauthorized`.
3. **Criação válida e blindagem de `status`/`usuarioId`**:
   - Chamar `POST /atendimentos` com `tokenA` informando `clienteId` de A, `dataHora` e múltiplos serviços de A (opcionalmente enviando `status: "CONCLUIDO"` e `usuarioId` de B no corpo) → retorno `201 Created`, header `Location: /atendimentos/{id}`, `status: "AGENDADO"`, `valorTotal` igual à soma dos preços padrão vigentes dos serviços, `cliente` resumida (`id`, `nome`, `telefone`) e `itens` vinculados, sem expor `usuarioId`.
4. **Validação de entrada**:
   - Enviar `POST /atendimentos` com `servicos: []`, sem `clienteId`, sem `dataHora` ou com item `{ "servicoId": null }` → retorno `400 Bad Request` com `fieldErrors` padronizado em `ApiErrorResponse`.
5. **Listagem geral, diária e por período**:
   - `GET /atendimentos` com `tokenA` → apenas atendimentos de A, ordenados cronologicamente por `dataHora`;
   - `GET /atendimentos?data=YYYY-MM-DD` → inclui atendimentos do primeiro (`00:00:00`) ao último instante (`23:59:59`) do dia informado;
   - `GET /atendimentos?inicio=YYYY-MM-DD&fim=YYYY-MM-DD` → inclui toda a faixa (inclusive `inicio == fim`);
   - `GET /atendimentos?inicio=2026-12-25&fim=2026-12-20`, apenas `?inicio=2026-12-20`, ou `?data=2026-12-20&inicio=2026-12-20&fim=2026-12-25` → retorno `400 Bad Request` com `ApiErrorResponse`.
   - `GET /atendimentos?data=data-invalida` → retorno `400 Bad Request` com `ApiErrorResponse`.
6. **Detalhamento unitário e preservação histórica**:
   - `GET /atendimentos/{idDeA}` com `tokenA` → `200 OK`;
   - Alterar o preço padrão de um serviço de A e inativar logicamente a cliente ou um serviço utilizado → `GET /atendimentos/{idDeA}` continua retornando `200 OK` com `precoPraticado` e `valorTotal` originais preservados.
7. **Isolamento cruzado e atomicidade (`404` anti-enumeração)**:
   - `POST /atendimentos` com `tokenA` usando `clienteId` de B → `404 Not Found`;
   - `POST /atendimentos` com `tokenA` misturando um serviço válido de A com um serviço de B → `404 Not Found` e nenhum atendimento criado no banco;
   - `GET /atendimentos` com `tokenB` → não exibe nenhum atendimento de A;
   - `GET /atendimentos/{idDeA}` com `tokenB` → `404 Not Found` com `ApiErrorResponse`.

---

## Cenário 4 — Auditoria de Arquitetura Modular

Confirma que todos os novos artefatos de produção e teste residem exclusivamente dentro do módulo `agenda`, preservando os cinco pacotes de domínio existentes.

**Comando** (a partir da raiz do repositório):

```powershell
Get-ChildItem -Directory backend\src\main\java\com\br\lfp\jujubas | Select-Object Name
Get-ChildItem -Recurse -File backend\src\main\java\com\br\lfp\jujubas\agenda | Select-Object FullName
Get-ChildItem -Recurse -File backend\src\test\java\com\br\lfp\jujubas\agenda | Select-Object FullName
```

**Resultado Esperado**:
- Pacotes raiz preservados: `agenda`, `auth`, `catalogo`, `cliente`, `financeiro`.
- Todos os novos arquivos de produção (`dto`, `exception`, `service`, `controller`, além das novas consultas em `repository/AtendimentoRepository.java`) residem exclusivamente sob `com/br/lfp/jujubas/agenda/`.
- Todos os novos arquivos de teste residem exclusivamente sob `src/test/java/com/br/lfp/jujubas/agenda/`.
- Nenhuma alteração em `auth/`, `cliente/`, `catalogo/` ou `financeiro/`.
