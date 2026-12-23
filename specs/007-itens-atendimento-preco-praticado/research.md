# Pesquisa Técnica (Phase 0): Vinculação de Múltiplos Itens de Atendimento com Preservação de Preço Praticado

**Feature**: `007-itens-atendimento-preco-praticado` | **Card**: `[S3-02]` | **Data**: 2026-12-23 | **Plano**: [plan.md](./plan.md)

Este documento consolida as decisões técnicas que resolvem as incógnitas do Technical Context. Não restam itens `NEEDS CLARIFICATION`.

---

## R0 — Ponto de Partida: o que `[S3-01]` já entrega

**Achado**: `AtendimentoService.criar` (entregue em `006-criacao-listagem-atendimentos`) já:
- valida `clienteId` e cada `servicoId` via `DomainOwnershipGuard.requireOwned` + `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue` (404 anti-enumeração, com cache por `servicoId` para repetições);
- copia `Servico.precoPadrao` para `ItemAtendimento.precoPraticado` (`BigDecimal`, escala 2) e soma em `valorTotal`;
- grava `Atendimento` + itens por `CascadeType.ALL` em um único `atendimentoRepository.save` dentro de `@Transactional`.

**Lacunas a cobrir neste card**:
1. Preço específico opcional por item (`precoPraticado` na entrada) com validação monetária.
2. Regras de fotografia de preço e soma do total hoje estão "soltas" no serviço; devem passar a ser **regras de domínio** nas entidades do módulo `agenda`.
3. Prova automatizada explícita de que (a) reajustes no catálogo não alteram itens/total já gravados, (b) `valorTotal` enviado pelo cliente é ignorado, (c) falha em qualquer item impede qualquer gravação.
4. Contrato OpenAPI e documentação do controller atualizados para o novo campo opcional.

---

## R1 — Contrato de entrada do preço específico

**Decision**: Adicionar ao record `ItemAtendimentoRequest` o componente opcional `BigDecimal precoPraticado`, anotado com `@PositiveOrZero` e `@Digits(integer = 8, fraction = 2)`. Ausente/`null` ⇒ usa `Servico.precoPadrao` vigente.

**Rationale**:
- Espelha exatamente as restrições já declaradas na entidade `ItemAtendimento.precoPraticado` (`@PositiveOrZero`, `@Digits(8,2)`) e na coluna `NUMERIC(10,2)` da `V1`, garantindo que nada válido na entrada falhe na persistência (zero `500`).
- Zero é aceito (cortesia), negativo é recusado, mais de 2 casas é recusado (sem arredondamento silencioso) — conforme Assumptions da spec.
- Erros de Bean Validation em elementos de lista já são convertidos pelo `GlobalSecurityExceptionHandler` (`MethodArgumentNotValidException`) em `400` com `fieldErrors[].field = "servicos[i].precoPraticado"`; valores não numéricos geram `HttpMessageNotReadableException` ⇒ `400` padronizado.

**Alternatives considered**:
- `@Positive` (recusar zero): rejeitado — impede registrar cortesias/bonificações, prática comum no salão.
- Arredondar para 2 casas (`HALF_EVEN`): rejeitado — altera silenciosamente um valor monetário informado pela profissional.
- Campo separado `desconto`/`ajuste` relativo ao preço padrão: rejeitado — aumenta a complexidade e ainda exige derivar um preço final; o preço final explícito é mais simples e auditável.

---

## R2 — Compatibilidade do record `ItemAtendimentoRequest`

**Decision**: Além do construtor canônico `(Long servicoId, BigDecimal precoPraticado)`, declarar no record um construtor de conveniência `ItemAtendimentoRequest(Long servicoId)` que delega com `precoPraticado = null`.

**Rationale**: As suítes existentes de `[S3-01]` (`AtendimentoServiceTest`, `AtendimentoContractAndErrorHandlingTest`, `AtendimentoControllerSecurityAndIsolationTest`) instanciam `new ItemAtendimentoRequest(10L)`; o construtor de conveniência evita alterar testes já aprovados. O JSON existente (`{ "servicoId": 10 }`) continua válido sem mudança, pois o campo é opcional.

**Alternatives considered**: Atualizar todas as chamadas dos testes antigos — rejeitado por gerar churn desnecessário em código já validado.

---

## R3 — Onde morar a regra de fotografia do preço e do cálculo do total

**Decision**: Encapsular as regras nas entidades do módulo `agenda`:
- `ItemAtendimento.registrar(Servico servico, BigDecimal precoInformado)` — fábrica estática que resolve `precoInformado != null ? precoInformado : servico.getPrecoPadrao()`, normaliza para escala 2 (`RoundingMode.UNNECESSARY`) e devolve um novo item com o valor **copiado** (`BigDecimal` é imutável, logo a referência guardada é uma fotografia independente).
- `Atendimento.recalcularValorTotal()` — soma `precoPraticado` de todos os `itens` (`BigDecimal.ZERO` + `add`, escala 2, `UNNECESSARY`) e atribui a `valorTotal`; é a **única** forma usada pelo serviço para definir o total.
- `AtendimentoService.criar` passa a apenas orquestrar: validar posse ⇒ criar itens via fábrica ⇒ `adicionarItem` ⇒ `recalcularValorTotal()` ⇒ `save`.

**Rationale**: Mantém a regra financeira dentro do domínio `agenda` (e não no `catalogo`), torna-a testável sem Spring nem banco, e prepara reuso direto por futura operação de substituição de itens e por `[S3-03]`.

**Alternatives considered**:
- Manter o cálculo no serviço: rejeitado — dispersa a invariante "total = soma dos itens" e dificulta reuso.
- `@PrePersist`/`@PreUpdate` recalculando o total: rejeitado — callbacks JPA são implícitos, não rodam em testes unitários e podem mascarar inconsistências.
- Coluna calculada/view no PostgreSQL: rejeitado — exige nova migration e conflita com `ddl-auto=validate` e com o padrão atual de coluna `valor_total` persistida.

---

## R4 — `valorTotal` enviado pelo cliente

**Decision**: Não declarar `valorTotal` (nem `status`/`usuarioId`) em `AtendimentoRequest`; propriedades desconhecidas continuam sendo ignoradas pela desserialização padrão do Spring Boot. Adicionar teste de contrato enviando `"valorTotal": 1.00` (e `precoPadrao` arbitrário) e verificando `201` com total calculado.

**Rationale**: Comportamento já comprovado em `[S3-01]` para `usuarioId`/`status` (`AtendimentoControllerSecurityAndIsolationTest`). Ignorar em vez de recusar evita quebrar clientes que reenviem objetos de resposta.

**Alternatives considered**: `FAIL_ON_UNKNOWN_PROPERTIES = true` para recusar com `400` — rejeitado por mudar comportamento global da API e quebrar testes de `cliente`/`catalogo`.

---

## R5 — Atomicidade e rollback

**Decision**: Manter `@Transactional` (leitura-escrita) em `AtendimentoService.criar` e a estratégia **fail-fast**: todas as validações (cliente, cada serviço, construção dos itens) ocorrem **antes** do único `atendimentoRepository.save(...)`, que persiste atendimento e itens por cascata. Qualquer `RuntimeException` (`DomainResourceNotFoundException`, violação de integridade) aciona rollback padrão do Spring.

**Rationale**: Nenhum `INSERT` é emitido se algum item for inválido; e falhas durante o flush são revertidas pela transação. Sem `saveAll` de itens separados (evita gravação parcial).

**Verificação automatizada** (sem nova infraestrutura): teste unitário garantindo `verify(atendimentoRepository, never()).save(any())` quando o 2º/3º item falha; teste de reflexão garantindo que `criar` está anotado com `@Transactional` com `readOnly = false`.

**Alternatives considered**: Testes de integração com Testcontainers/H2 para provar rollback físico — rejeitado neste card: adiciona dependências e infraestrutura inexistentes no projeto (princípio de custo zero/pragmatismo); a garantia vem do mecanismo padrão do Spring + fail-fast verificado.

---

## R6 — Prova de desacoplamento entre catálogo e histórico

**Decision**: Teste unitário de serviço que (1) cria atendimento com serviço de `precoPadrao = 80.00`, capturando a entidade persistida; (2) executa `servico.setPrecoPadrao(new BigDecimal("95.00"))` na **mesma instância** de `Servico` (simulando reajuste pelo módulo `catalogo`); (3) verifica que `item.getPrecoPraticado()` e `atendimento.getValorTotal()` permanecem `80.00`; (4) devolve a entidade capturada em `findWithDetalhesByIdAndUsuarioId` e verifica que `buscarPorId` e `listar` continuam respondendo `80.00`. Complementarmente, teste de mapeamento confirma que `precoPraticado` é coluna própria (`item_atendimento.preco_praticado`) e não há derivação a partir de `Servico`.

**Rationale**: Prova o invariante no nível do domínio (cópia de valor, não referência) e no contrato de leitura; no banco, `preco_praticado` é coluna independente sem FK de valor, e o módulo `catalogo` não escreve em `item_atendimento`.

**Alternatives considered**: Teste ponta a ponta com banco real — mesma justificativa de R5; coberto manualmente no [quickstart](./quickstart.md) (Cenário 3).

---

## R7 — Consulta de serviços: individual com cache vs. em lote

**Decision**: Manter consultas individuais `ServicoRepository.findByIdAndUsuarioIdAndAtivoTrue` com cache por `servicoId` dentro da requisição.

**Rationale**: Uso típico de 1 a 10 serviços por atendimento (SC-007 < 1 s é atendido com folga); consulta em lote exigiria novo método no repositório do módulo `catalogo`, violando a restrição de concentrar alterações em `agenda`.

**Alternatives considered**: `findAllByIdInAndUsuarioIdAndAtivoTrue` — rejeitado pela alteração no módulo `catalogo` e por exigir lógica extra para detectar IDs ausentes.

---

## R8 — Organização dos novos testes

**Decision**: Novos testes em subpacotes que espelham exatamente os pacotes de produção do módulo `agenda`:
- `src/test/java/com/br/lfp/jujubas/agenda/entity/AtendimentoValorTotalDomainTest.java`
- `src/test/java/com/br/lfp/jujubas/agenda/service/AtendimentoPrecoPraticadoServiceTest.java`
- `src/test/java/com/br/lfp/jujubas/agenda/controller/AtendimentoItensPrecoPraticadoContractTest.java`

As suítes existentes de `[S3-01]` em `com.br.lfp.jujubas.agenda` permanecem inalteradas (devem continuar passando).

**Rationale**: Atende à restrição explícita do card de espelhar os pacotes; os testes `@WebMvcTest` em subpacote continuam encontrando `JujubasApplication` ao subir na hierarquia de pacotes.

**Alternatives considered**: Mover os testes existentes para subpacotes — rejeitado (fora do escopo, churn sem ganho funcional).

---

## R9 — Escopo de atualização de itens

**Decision**: Somente criação (FR-015). Nenhum endpoint `PUT/PATCH` de itens neste card.

**Rationale**: Alinhado à Definition of Done do card e à resolução registrada na spec; as regras de domínio de R3 ficam prontas para reuso em card futuro.
