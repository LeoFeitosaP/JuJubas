# Feature Specification: Vinculação de Múltiplos Itens de Atendimento com Preservação de Preço Praticado e Cálculo Automático do Valor Total

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-23  
**Status**: Draft  
**Clarifications**: FR-015 resolvido pela opção de menor escopo (somente criação), alinhada à Definition of Done do card, ao prosseguir para `/speckit.plan` sem resposta explícita (2026-12-23).  
**Input**: User description: "Implementar o card [S3-02] — Vinculação de múltiplos ItemAtendimento com preservação de `preco_praticado` e cálculo automático de `valor_total` no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Registro Atômico de Atendimento com Múltiplos Serviços (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero registrar em um único atendimento vários serviços do meu catálogo (por exemplo, Corte + Coloração + Hidratação), para que o atendimento reflita fielmente tudo o que foi combinado com a cliente, com todos os itens gravados juntos ou nenhum gravado em caso de problema.

**Why this priority**: É comum no salão uma mesma cliente realizar vários procedimentos na mesma visita; sem o registro atômico de múltiplos itens, o atendimento fica incompleto ou inconsistente, comprometendo agenda, histórico e faturamento.

**Independent Test**: Pode ser testada de forma independente criando um atendimento com três serviços ativos próprios e verificando que o atendimento e os três itens foram gravados juntos, cada item associado ao atendimento e ao respectivo serviço; e, em seguida, repetindo a operação com um item inválido no meio da lista e verificando que nada foi gravado.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada com uma cliente ativa própria e três serviços ativos do próprio catálogo, **When** ela registra um atendimento informando os três serviços, **Then** o sistema grava o atendimento e exatamente três itens vinculados a ele, cada um associado ao serviço correto, e retorna o atendimento completo com o detalhamento de cada item.
2. **Given** uma solicitação com dois serviços válidos próprios e um terceiro serviço inexistente, inativo ou pertencente a outra profissional, **When** a cabeleireira tenta registrar o atendimento, **Then** a operação é integralmente recusada com resposta uniforme de recurso inexistente ou indisponível, e nenhum atendimento nem item (nem mesmo os válidos) permanece gravado.
3. **Given** uma solicitação com o mesmo serviço repetido duas vezes na lista, **When** a cabeleireira registra o atendimento, **Then** o sistema grava um item para cada entrada informada, e cada uma contribui para o valor total.
4. **Given** uma falha inesperada de gravação em qualquer um dos itens durante o registro, **When** a operação é interrompida, **Then** nenhum dado parcial do atendimento ou de seus itens permanece armazenado.

---

### User Story 2 - Preservação do Preço Praticado (Fotografia do Preço) (Priority: P1)

Como cabeleireira, quero que o valor cobrado por cada serviço em um atendimento fique congelado no momento do registro, para que reajustes futuros na minha tabela de preços nunca alterem o histórico financeiro de atendimentos já registrados.

**Why this priority**: A integridade do histórico financeiro é regra inviolável do negócio: o faturamento, a divisão 60%/40% e a conferência com clientes dependem de valores passados imutáveis frente a mudanças no catálogo.

**Independent Test**: Pode ser testada de forma independente registrando um atendimento com serviços de preço conhecido, alterando depois o preço padrão desses serviços no catálogo e consultando novamente o atendimento (individualmente e na listagem), confirmando que os preços dos itens e o valor total permanecem idênticos aos originais.

**Acceptance Scenarios**:

1. **Given** um serviço do catálogo com preço padrão de R$ 80,00, **When** a cabeleireira registra um atendimento com esse serviço sem informar preço específico, **Then** o item é gravado com preço praticado de R$ 80,00, copiado do preço vigente no momento do registro.
2. **Given** um atendimento já registrado com item de preço praticado R$ 80,00 e valor total R$ 80,00, **When** a cabeleireira altera o preço padrão desse serviço no catálogo para R$ 95,00, **Then** a consulta detalhada e a listagem do atendimento continuam exibindo preço praticado R$ 80,00 e valor total R$ 80,00.
3. **Given** um serviço com preço padrão de R$ 120,00, **When** a cabeleireira registra o atendimento informando para esse item um preço específico de R$ 100,00 (desconto negociado), **Then** o item é gravado com preço praticado de R$ 100,00, e o preço padrão do serviço no catálogo permanece R$ 120,00.
4. **Given** uma solicitação em que um item informa preço específico negativo, com mais de duas casas decimais ou acima do limite monetário suportado, **When** o sistema valida os dados de entrada, **Then** a operação é recusada com mensagem de validação clara e padronizada, sem gravar nada.
5. **Given** um atendimento já registrado, **When** o serviço vinculado é posteriormente inativado no catálogo, **Then** o atendimento continua exibindo o item com seu preço praticado original e o valor total inalterado.

---

### User Story 3 - Cálculo Automático e Confiável do Valor Total (Priority: P1)

Como cabeleireira, quero que o valor total de cada atendimento seja calculado automaticamente pelo sistema a partir dos itens registrados, para não precisar somar manualmente e para ter a garantia de que o total nunca diverge dos serviços cobrados.

**Why this priority**: O valor total alimenta diretamente o resumo financeiro (divisão salão/profissional e saldo líquido); qualquer divergência ou manipulação compromete toda a apuração financeira.

**Independent Test**: Pode ser testada de forma independente registrando atendimentos com combinações de preços (inclusive centavos e preços específicos), e também enviando um valor total arbitrário na solicitação, verificando em todos os casos que o total retornado e armazenado é exatamente a soma dos preços praticados dos itens.

**Acceptance Scenarios**:

1. **Given** um atendimento com itens de preço praticado R$ 45,50, R$ 120,00 e R$ 60,25, **When** o atendimento é registrado, **Then** o valor total gravado e retornado é exatamente R$ 225,75, sem qualquer arredondamento ou perda de centavos.
2. **Given** uma solicitação que tenta informar um valor total arbitrário (por exemplo, R$ 1,00) junto com os itens, **When** o atendimento é registrado, **Then** o sistema ignora o valor enviado e grava o valor total calculado a partir dos itens.
3. **Given** atendimentos registrados, **When** a cabeleireira consulta a listagem da agenda ou o detalhamento de um atendimento, **Then** cada atendimento apresenta o valor total calculado e, para cada item, o identificador do serviço, os dados resumidos do serviço (categoria e nome/variação) e o preço praticado.
4. **Given** um atendimento composto apenas por itens com preço praticado igual a zero (cortesia), **When** ele é registrado, **Then** o valor total gravado é R$ 0,00 sem erro.

---

### User Story 4 - Isolamento de Domínio na Vinculação de Serviços (Priority: P1)

Como cabeleireira proprietária do meu catálogo, quero a garantia de que nenhum atendimento possa ser composto com serviços de outra profissional, nem por mim nem por terceiros, mantendo os preços e catálogos de cada profissional estritamente isolados.

**Why this priority**: O isolamento entre contas é requisito inviolável de segurança e privacidade; vincular serviço alheio vazaria preços e corromperia o histórico financeiro de ambas as profissionais.

**Independent Test**: Pode ser testada de forma independente com duas profissionais (A e B), fazendo a Profissional A tentar registrar atendimentos com serviços da Profissional B (isoladamente ou misturados com serviços próprios), e enviando solicitações sem credencial válida.

**Acceptance Scenarios**:

1. **Given** um serviço pertencente à Profissional B, **When** a Profissional A tenta registrar um atendimento incluindo esse serviço (sozinho ou junto com serviços próprios), **Then** a operação é recusada com resposta uniforme de recurso inexistente ou indisponível, sem gravação parcial e sem revelar a existência ou o preço do serviço alheio.
2. **Given** uma solicitação de registro de atendimento sem credencial, com credencial inválida, adulterada ou expirada, **When** ela é recebida, **Then** o sistema a bloqueia antes de executar qualquer regra de vinculação ou cálculo.

---

### Edge Cases

- **Lista de itens ausente, nula ou vazia, ou item sem referência de serviço**: recusada com erro padronizado de validação, sem gravação.
- **Mistura de itens válidos e inválidos**: qualquer item com serviço inexistente, inativo ou de outra profissional invalida toda a operação (tudo ou nada).
- **Serviço repetido na mesma lista**: cada ocorrência gera seu próprio item e soma no valor total.
- **Preço específico igual a zero**: aceito (cortesia ou bonificação); contribui com R$ 0,00 no total.
- **Preço específico negativo, com mais de duas casas decimais, acima do limite monetário suportado ou em formato não numérico**: recusado com erro padronizado de validação.
- **Preço específico ausente em parte dos itens**: itens sem preço específico usam o preço padrão vigente do serviço; itens com preço específico usam o valor informado; ambos convivem no mesmo atendimento.
- **Valor total informado pelo cliente da API**: sempre ignorado; o total é derivado exclusivamente dos itens no servidor.
- **Soma com centavos**: o valor total deve ser a soma exata, sem arredondamentos intermediários nem perda de precisão.
- **Reajuste, inativação ou alteração de nome do serviço no catálogo após o registro**: não alteram o preço praticado nem o valor total já gravados.
- **Falha durante a gravação de qualquer item**: nenhum dado parcial permanece armazenado.
- **Carga malformada ou tipos incompatíveis**: tratados como erro de entrada padronizado, sem expor detalhes técnicos internos e sem falha interna inesperada.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE permitir que uma cabeleireira autenticada registre um atendimento contendo um ou mais itens de serviço, aceitando múltiplos serviços distintos e repetições do mesmo serviço na mesma solicitação.
- **FR-002**: O sistema DEVE gravar o atendimento e todos os seus itens em uma única unidade atômica de gravação: ou todos os registros são persistidos, ou nenhum é, em caso de falha de validação, de verificação de propriedade ou de gravação.
- **FR-003**: O sistema DEVE manter cada item associado corretamente ao atendimento ao qual pertence e ao serviço do catálogo correspondente.
- **FR-004**: Para cada item sem preço específico informado, o sistema DEVE copiar o preço padrão vigente do serviço no momento do registro para o preço praticado do item.
- **FR-005**: O sistema DEVE permitir, opcionalmente, que cada item informe um preço específico (ajuste ou desconto negociado); quando informado, esse valor DEVE ser maior ou igual a zero, ter no máximo duas casas decimais e respeitar o limite monetário suportado pelo sistema, sendo então gravado como preço praticado do item sem alterar o preço padrão do serviço no catálogo.
- **FR-006**: O preço praticado de cada item, uma vez gravado, DEVE ser independente do catálogo: alterações posteriores de preço padrão, nome ou situação (ativo/inativo) do serviço NÃO DEVEM modificar o preço praticado do item nem o valor total do atendimento.
- **FR-007**: O sistema DEVE calcular e gravar o valor total do atendimento como a soma exata dos preços praticados de todos os seus itens, com precisão de centavos e sem arredondamentos intermediários.
- **FR-008**: O sistema DEVE ignorar qualquer valor total enviado na solicitação, derivando o total exclusivamente dos itens validados no servidor.
- **FR-009**: As respostas de registro, listagem e detalhamento de atendimentos DEVEM apresentar o valor total calculado e, para cada item, o identificador do item, o identificador do serviço, os dados resumidos do serviço (categoria e nome/variação) e o preço praticado.
- **FR-010**: O sistema DEVE validar que a lista de itens não seja ausente nem vazia e que nenhum item tenha referência de serviço ausente, rejeitando a solicitação com erro padronizado de validação de entrada.
- **FR-011**: O sistema DEVE validar que todos os serviços referenciados existam, estejam ativos e pertençam à cabeleireira autenticada; caso qualquer serviço falhe nessa verificação, DEVE recusar toda a operação com resposta uniforme de recurso inexistente ou indisponível (anti-enumeração), sem revelar dados de outras profissionais.
- **FR-012**: O sistema DEVE exigir credencial autenticada válida para todas as operações de vinculação de itens e cálculo, resolvendo a profissional exclusivamente a partir da credencial e ignorando qualquer identificador de profissional enviado na solicitação.
- **FR-013**: O sistema DEVE utilizar exclusivamente estruturas dedicadas de entrada e saída, sem expor diretamente as entidades internas de persistência.
- **FR-014**: O sistema DEVE tratar de forma global e padronizada todos os erros previstos (validação, carga malformada, credenciais e recursos inexistentes/indisponíveis), sem expor rastreamentos técnicos e sem falhas internas inesperadas.
- **FR-015**: Esta entrega DEVE limitar a vinculação de itens e o cálculo do valor total ao momento da criação do atendimento; nenhuma operação de alteração ou substituição de itens de atendimentos já registrados é disponibilizada, de modo que os itens e o valor total gravados permanecem imutáveis pelas operações desta entrega.
- **FR-016**: Toda a lógica de vinculação de itens, definição do preço praticado e cálculo do valor total DEVE permanecer encapsulada no domínio de Agenda, consultando o domínio de Catálogo apenas para leitura e verificação de propriedade dos serviços, sem introduzir regras de atendimento no Catálogo e preservando a arquitetura modular dos cinco domínios (Acesso/Conta, Clientes, Catálogo, Agenda, Financeiro), com testes automatizados espelhando a organização do domínio de Agenda.
- **FR-017**: A entrega DEVE incluir verificação automatizada demonstrando que a alteração do preço padrão de um serviço no catálogo não modifica o preço praticado nem o valor total de atendimentos previamente registrados, e que uma falha em qualquer item da lista resulta em ausência total de gravação.

### Key Entities

- **Atendimento** (domínio de Agenda): Registro de um horário/atendimento de uma cabeleireira para uma cliente. Atributos relevantes a esta entrega: identificador, profissional proprietária, coleção de itens e `valor total` (valor monetário exato, não negativo, com precisão de centavos, sempre igual à soma dos preços praticados dos itens).
- **Item de Atendimento** (domínio de Agenda): Vínculo entre um atendimento e um serviço do catálogo. Atributos: identificador, referência ao atendimento, referência ao serviço e `preço praticado` (valor monetário exato, não negativo, com precisão de centavos), que é uma fotografia independente do preço do catálogo no momento do registro ou um valor específico informado.
- **Serviço do Catálogo** (domínio de Catálogo, somente leitura nesta entrega): Fonte do `preço padrão` vigente, da `categoria` e do `nome/variação`; deve ser ativo e pertencer à profissional autenticada no momento do registro.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta autenticada que delimita a fronteira de isolamento dos atendimentos e dos serviços vinculáveis.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos atendimentos válidos com múltiplos serviços são gravados com todos os itens informados (mesma quantidade de itens que entradas na solicitação), cada um associado ao serviço correto.
- **SC-002**: Em 100% das tentativas com ao menos um item inválido (inexistente, inativo, de outra profissional ou com preço específico inválido), 0 registros de atendimento ou de itens permanecem gravados.
- **SC-003**: Em 100% dos atendimentos registrados, o valor total é exatamente igual à soma dos preços praticados dos itens, com 0 divergências de centavos, inclusive quando a solicitação tenta informar um total diferente.
- **SC-004**: Após qualquer reajuste, renomeação ou inativação de serviços no catálogo, 100% dos atendimentos previamente registrados mantêm preços praticados e valores totais idênticos aos originais.
- **SC-005**: 100% das tentativas de vincular serviços de outra profissional são bloqueadas, com 0 vazamentos de dados (existência ou preço) do catálogo alheio.
- **SC-006**: 100% das solicitações inválidas ou malformadas recebem resposta padronizada de erro de entrada, com 0 falhas internas inesperadas.
- **SC-007**: O registro de um atendimento com até 10 serviços é concluído e confirmado para a cabeleireira em menos de 1 segundo em condições normais de uso.

## Assumptions

- Esta entrega evolui diretamente o fluxo de criação, listagem e detalhamento de atendimentos entregue em `006-criacao-listagem-atendimentos` (`[S3-01]`), reaproveitando a resolução da profissional autenticada e a política anti-enumeração de `[S2-01]` e os padrões de isolamento e inativação lógica de `[S2-02]`/`[S2-03]`.
- O preço específico por item é **opcional**; na sua ausência, o preço praticado é obrigatoriamente o preço padrão vigente do serviço. Valor zero é aceito para representar cortesias; valores negativos são sempre recusados.
- O limite monetário e a precisão seguem o padrão já estabelecido no projeto para valores monetários (duas casas decimais, até 8 dígitos inteiros); valores com mais de duas casas decimais são recusados em vez de arredondados, evitando alterações silenciosas de valor.
- Serviços inativos não podem ser vinculados a novos registros, mas itens já gravados que referenciam serviços inativados posteriormente permanecem íntegros e visíveis.
- Não há limite máximo de itens por atendimento definido pelo negócio nesta entrega; considera-se uso típico de 1 a 10 serviços por atendimento.
- Transições de situação do atendimento (`CONCLUIDO`/`CANCELADO`) pertencem ao card `[S3-03]` e o registro da ficha técnica ao card `[S3-04]`; ambos estão fora do escopo desta entrega.
- A alteração/substituição de itens de um atendimento já registrado (com recálculo do valor total) está fora do escopo desta entrega e poderá ser tratada em card futuro; as regras de preço praticado e cálculo definidas aqui deverão ser reutilizadas nessa evolução.
- O consumo do valor total pelo resumo financeiro (divisão 60%/40%) pertence ao domínio Financeiro e está fora do escopo desta entrega, que apenas garante a integridade do valor gravado.
