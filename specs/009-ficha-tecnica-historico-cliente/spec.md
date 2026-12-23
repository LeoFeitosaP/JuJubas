# Feature Specification: Ficha Técnica e Histórico Cronológico por Cliente com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-23  
**Status**: Draft  
**Input**: User description: "Implementar o card [S3-04] — Salvamento e Consulta do Histórico de Ficha Técnica por Cliente com isolamento de domínio por cabeleireira no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Registro e Edição de Anotações Técnicas no Atendimento (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero registrar, consultar e atualizar anotações técnicas em texto livre (fórmulas, misturas, proporções de tintas, colorações, tempos de pausa e observações técnicas) nos meus atendimentos — tanto no momento da conclusão quanto em edições posteriores pós-atendimento — para manter uma ficha técnica fiel e precisa de cada procedimento realizado.

**Why this priority**: A ficha técnica é um dos maiores diferenciais operacionais do salão, permitindo que a cabeleireira repita ou ajuste fórmulas em atendimentos futuros com segurança e consistência. Sem a gravação e a edição confiável das anotações técnicas, o histórico da cliente perde seu principal valor clínico e profissional.

**Independent Test**: Pode ser testada de forma independente registrando, editando e limpando anotações técnicas em atendimentos próprios (incluindo textos longos com múltiplas linhas e atendimentos já concluídos), além de concluir um atendimento informando ou omitindo anotações técnicas, e confirmando que o texto é persistido corretamente e que situação, data e hora, cliente, itens, preços praticados e valor total permanecem integralmente preservados.

**Acceptance Scenarios**:

1. **Given** um atendimento próprio sem anotações técnicas registradas, **When** a cabeleireira autenticada registra anotações técnicas pela operação dedicada, **Then** o sistema persiste o texto informado (com remoção apenas de espaços em branco externos), preserva integralmente situação, data e hora, cliente, itens de atendimento, preços praticados e valor total, e retorna a representação completa e atualizada do atendimento.
2. **Given** um atendimento próprio que já possui anotações técnicas (inclusive um atendimento na situação `CONCLUIDO`), **When** a cabeleireira atualiza o campo com um texto novo e longo contendo múltiplas linhas, acentuação, proporções e caracteres especiais, **Then** o sistema substitui integralmente as anotações anteriores sem truncamento, mantém inalterados situação, data e hora, cliente, itens, preços praticados e valor total, e retorna a representação completa e atualizada do atendimento.
3. **Given** um atendimento próprio na situação `AGENDADO` (sem ou com anotações técnicas pré-registradas), **When** a cabeleireira conclui o atendimento enviando novas anotações técnicas, **Then** o sistema registra atomicamente a situação `CONCLUIDO` junto com as anotações enviadas; **e When** a cabeleireira conclui um atendimento `AGENDADO` omitindo o campo de anotações quando já havia texto pré-registrado, **Then** o sistema transita para `CONCLUIDO` preservando integralmente as anotações pré-existentes.
4. **Given** um atendimento próprio com anotações técnicas preenchidas, **When** a cabeleireira envia na operação dedicada um valor nulo, vazio ou composto apenas por espaços em branco, **Then** o sistema limpa e normaliza as anotações técnicas como ausentes, preservando todos os demais dados do atendimento.
5. **Given** um atendimento cujas anotações técnicas foram registradas, alteradas ou limpas, **When** a cabeleireira consulta novamente o detalhamento individual do atendimento ou a agenda, **Then** o registro exibe o estado atualizado das anotações técnicas e os mesmos itens e valores originais.

---

### User Story 2 - Consulta do Histórico Cronológico Completo (Ficha Técnica) por Cliente (Priority: P1)

Como cabeleireira, quero consultar no perfil de uma cliente o histórico cronológico completo de todos os seus atendimentos, ordenado do mais recente para o mais antigo, visualizando os procedimentos realizados e as respectivas anotações técnicas, para me preparar rapidamente para o próximo atendimento e oferecer continuidade de qualidade.

**Why this priority**: Reunir em uma única visualização ordenada todos os serviços já feitos, seus valores praticados e as fórmulas usadas transforma os registros isolados de agenda em um prontuário completo da cliente, essencial para alimentar o perfil e a visualização detalhada no aplicativo (`[S5-04]`).

**Independent Test**: Pode ser testada de forma independente consultando o histórico de clientes próprias em três cenários: cliente com múltiplos atendimentos em datas distintas (verificando ordenação decrescente e completude de dados e procedimentos), cliente sem nenhum atendimento (verificando retorno de sucesso com lista vazia) e cliente com serviços posteriormente reajustados ou inativados (verificando preservação histórica).

**Acceptance Scenarios**:

1. **Given** uma cliente própria com múltiplos atendimentos registrados em datas e horas distintas, **When** a cabeleireira consulta o histórico/ficha técnica dessa cliente, **Then** o sistema retorna todos os atendimentos ordenados por data e hora de forma decrescente (do mais recente para o mais antigo), contendo em cada registro: identificador do atendimento, data e hora, situação, valor total, anotações técnicas e a lista de procedimentos/serviços realizados com categoria, nome ou variação do serviço e preço praticado.
2. **Given** uma cliente própria que ainda não possui nenhum atendimento registrado, **When** a cabeleireira consulta o histórico dessa cliente, **Then** o sistema responde com sucesso retornando uma lista vazia.
3. **Given** uma cliente própria cujo cadastro foi posteriormente inativado logicamente ou cujos serviços realizados tiveram o preço padrão alterado ou foram inativados no catálogo após os atendimentos, **When** a cabeleireira consulta o histórico dessa cliente, **Then** todos os registros históricos continuam acessíveis e exibem fielmente a categoria, o nome ou variação do serviço, os preços praticados originais, o valor total e as anotações técnicas da época.
4. **Given** uma cliente própria com grande volume de atendimentos e múltiplos procedimentos por atendimento, **When** a cabeleireira consulta o histórico completo, **Then** o sistema entrega todos os registros consolidados sem omitir procedimentos e sem degradação progressiva de desempenho decorrente de buscas repetitivas por item.

---

### User Story 3 - Isolamento Estrito de Domínio e Segurança na Ficha Técnica e no Histórico (Priority: P1)

Como cabeleireira proprietária da minha carteira de clientes e da minha agenda, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam alterar anotações técnicas ou consultar históricos de clientes, e de que nenhuma outra profissional possa acessar, editar ou inferir a existência de clientes ou atendimentos pertencentes à minha conta.

**Why this priority**: As anotações técnicas e o histórico de atendimentos contêm informações sensíveis de clientes e segredos profissionais do atendimento. Garantir isolamento estrito por conta profissional e impedir enumeração entre contas são princípios invioláveis de segurança e privacidade da plataforma.

**Independent Test**: Pode ser testada de forma independente enviando solicitações sem credencial ou com credencial inválida/adulterada/expirada para edição de anotações e consulta de histórico, além de simular duas profissionais independentes (Profissional A e Profissional B) tentando editar anotações ou consultar histórico de registros alheios e identificadores inexistentes, verificando respostas uniformes e ausência de alterações indevidas.

**Acceptance Scenarios**:

1. **Given** qualquer operação de registro/edição de anotações técnicas ou de consulta de histórico por cliente, **When** uma solicitação é enviada sem credencial autenticada, com credencial malformada, adulterada ou expirada, **Then** o sistema bloqueia imediatamente a operação antes de executar qualquer regra de negócio ou consultar dados.
2. **Given** um atendimento pertencente à Profissional B, **When** a Profissional A tenta registrar ou editar as anotações técnicas desse atendimento, **Then** o sistema bloqueia a operação com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração), mantendo o registro da Profissional B completamente inalterado.
3. **Given** uma cliente pertencente à Profissional B (tenha ela atendimentos ou não), **When** a Profissional A tenta consultar o histórico ou ficha técnica dessa cliente, **Then** o sistema bloqueia a operação com a mesma resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração), sem revelar a existência da cliente nem de seus atendimentos.
4. **Given** um identificador de atendimento ou de cliente inexistente, **When** uma cabeleireira autenticada tenta editar anotações técnicas desse atendimento ou consultar o histórico dessa cliente, **Then** o sistema retorna exatamente a mesma resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada.

---

### User Story 4 - Filtragem Opcional do Histórico Técnico da Cliente (Priority: P2)

Como cabeleireira, quero poder filtrar opcionalmente o histórico cronológico de uma cliente por situação do atendimento ou pela presença de anotações técnicas preenchidas, mantendo por padrão a exibição completa, para encontrar rapidamente apenas procedimentos concluídos ou somente registros com fórmulas anotadas.

**Why this priority**: Embora a visualização completa já entregue o valor central da ficha técnica, filtros opcionais agilizam a rotina de consulta quando a cliente possui um histórico extenso.

**Independent Test**: Pode ser testada de forma independente sobre uma cliente própria com atendimentos variados (`AGENDADO`, `CONCLUIDO` e `CANCELADO`, com e sem anotações técnicas), verificando o comportamento sem filtros, com filtro por situação, com filtro por presença de anotações técnicas e com ambos os filtros combinados.

**Acceptance Scenarios**:

1. **Given** uma cliente própria com atendimentos em múltiplas situações, com e sem anotações técnicas, **When** a cabeleireira consulta o histórico sem informar filtros, **Then** o sistema retorna o histórico cronológico completo da cliente (todas as situações, com ou sem anotações técnicas).
2. **Given** a mesma cliente própria, **When** a cabeleireira filtra o histórico por uma situação específica (por exemplo, apenas `CONCLUIDO`), **Then** o sistema retorna apenas os atendimentos dessa cliente na situação solicitada, mantendo a ordem cronológica decrescente.
3. **Given** a mesma cliente própria, **When** a cabeleireira filtra o histórico pela presença de anotações técnicas, **Then** o sistema retorna apenas os atendimentos que possuem anotações técnicas preenchidas (não vazias), mantendo a ordem cronológica decrescente.
4. **Given** a mesma cliente própria, **When** a cabeleireira combina o filtro de situação e o filtro de presença de anotações técnicas, **Then** o sistema retorna somente a interseção correspondente em ordem cronológica decrescente, ou uma lista vazia com resposta de sucesso caso nenhum registro atenda aos critérios.

---

### Edge Cases

- **Anotações técnicas extensas e com caracteres especiais**: textos longos com quebras de linha, acentuação, proporções numéricas (por exemplo, `1:1.5`), símbolos e marcas de produtos devem ser armazenados e devolvidos integralmente sem truncamento, aplicando remoção apenas de espaços em branco nas extremidades.
- **Diferença semântica entre limpar na edição dedicada e omitir na conclusão**: na operação dedicada de edição de anotações técnicas, enviar valor nulo, vazio ou composto apenas por espaços limpa explicitamente as anotações registradas; já na operação de conclusão (`[S3-03]`), omitir o campo de anotações técnicas quando já existem anotações pré-gravadas no atendimento deve preservá-las intactas.
- **Empate exato de data e hora no histórico**: quando dois ou mais atendimentos da mesma cliente compartilham exatamente a mesma data e hora, a ordenação deve aplicar critério de desempate determinístico (priorizando o registro mais recente), e a lista de procedimentos dentro de cada atendimento deve manter ordenação determinística e consistente.
- **Cliente própria inativada logicamente**: a inativação cadastral de uma cliente não apaga nem bloqueia o acesso da cabeleireira proprietária ao histórico técnico já construído para essa cliente.
- **Serviços alterados ou inativados após o atendimento**: mudanças futuras de preço padrão, categoria ou situação ativa no catálogo não podem modificar os preços praticados históricos nem impedir a exibição dos procedimentos no histórico da cliente.
- **Edição de anotações em qualquer situação do atendimento**: registrar ou editar anotações técnicas em atendimentos `AGENDADO`, `CONCLUIDO` ou `CANCELADO` jamais pode alterar a situação do atendimento, a data e hora, a cliente vinculada, os itens de atendimento, os preços praticados individuais ou o valor total gravado.
- **Identificadores ou parâmetros de filtro inválidos**: identificadores fora do formato esperado ou valores de filtro desconhecidos (como uma situação inexistente ou indicador booleano malformado) devem ser rejeitados com resposta clara e padronizada de erro de validação de entrada, sem expor detalhes internos e sem gerar falhas internas inesperadas.
- **Defesa em profundidade no isolamento de consulta**: além de validar previamente que a cliente existe e pertence à cabeleireira autenticada, a consulta de atendimentos do histórico deve sempre filtrar explicitamente pela conta da cabeleireira autenticada, garantindo que nenhum dado alheio seja retornado mesmo em cenários anômalos.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar uma operação dedicada para registrar ou atualizar o campo de anotações técnicas (texto livre com suporte a textos longos) de um atendimento pertencente à cabeleireira autenticada, retornando a representação completa e atualizada do atendimento.
- **FR-002**: Na operação dedicada de atualização de anotações técnicas, o sistema DEVE normalizar o texto recebido (removendo espaços em branco externos de textos preenchidos e convertendo valor nulo, vazio ou composto exclusivamente por espaços em branco em ausência de anotação) e DEVE preservar integralmente situação, data e hora, cliente vinculada, itens de atendimento, preços praticados e valor total.
- **FR-003**: O sistema DEVE manter plena compatibilidade com o fluxo de conclusão do atendimento (`[S3-03]`): permitir informar ou atualizar anotações técnicas de forma atômica no ato da conclusão, preservar anotações técnicas já existentes quando o campo for omitido na conclusão e permitir ajustes posteriores por meio da operação dedicada.
- **FR-004**: O sistema DEVE disponibilizar uma operação dedicada de consulta do histórico cronológico completo (ficha técnica) no perfil de uma cliente, ordenando os atendimentos por data e hora em ordem decrescente (do mais recente para o mais antigo) com critério de desempate determinístico.
- **FR-005**: Cada registro retornado no histórico da cliente DEVE conter: identificador do atendimento, data e hora, situação, valor total, anotações técnicas e a lista ordenada de procedimentos/serviços realizados, trazendo categoria, nome ou variação do serviço e preço praticado de cada item.
- **FR-006**: Quando a cliente existir e pertencer à cabeleireira autenticada, mas não possuir atendimentos registrados (ou nenhum atendimento atender aos filtros opcionais informados), o sistema DEVE responder com sucesso retornando uma lista vazia.
- **FR-007**: A consulta do histórico da cliente DEVE oferecer suporte a filtros opcionais e combináveis por situação do atendimento (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) e por presença de anotações técnicas preenchidas, mantendo como comportamento padrão o retorno integral do histórico cronológico da cliente.
- **FR-008**: Todas as operações de registro/edição de anotações técnicas e de consulta do histórico por cliente DEVEM exigir credencial autenticada válida, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio, e resolvendo a identidade da cabeleireira exclusivamente pelo contexto centralizado do domínio de Acesso/Conta.
- **FR-009**: No registro ou atualização de anotações técnicas, o sistema DEVE validar que o atendimento existe e pertence à cabeleireira autenticada; em caso contrário, DEVE retornar a resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração), sem alterar nenhum registro.
- **FR-010**: Na consulta do histórico por cliente, o sistema DEVE aplicar defesa em profundidade: validar previamente que a cliente existe e pertence à cabeleireira autenticada e filtrar explicitamente a busca de atendimentos pela cabeleireira proprietária; tentativas de consultar cliente inexistente ou pertencente a outra profissional DEVEM retornar a mesma resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração).
- **FR-011**: O carregamento do histórico da cliente (atendimentos, respectivos itens e informações dos serviços vinculados) DEVE ser realizado de forma consolidada e eficiente, evitando buscas repetitivas por registro e prevenindo degradação progressiva à medida que o histórico da cliente cresce.
- **FR-012**: Todas as operações DEVEM utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência, com tratamento global padronizado de erros para todos os cenários previstos (credenciais ausentes ou inválidas, entradas ou filtros inválidos e recurso inexistente ou indisponível), sem expor detalhes técnicos internos e sem gerar falhas internas inesperadas.
- **FR-013**: A organização interna DEVE respeitar integralmente a separação modular dos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), sem introduzir dependências circulares entre domínios: o domínio de Agenda permanece responsável pela persistência das anotações técnicas e pela consulta consolidada dos atendimentos por cliente, enquanto a exposição do histórico no perfil da cliente integra-se de forma limpa, reutilizando o mecanismo centralizado de resolução da usuária autenticada e as representações já estabelecidas.
- **FR-014**: A entrega DEVE incluir verificação automatizada espelhando os domínios alterados e cobrindo os fluxos principais e de segurança: registro, edição (incluindo texto longo e pós-conclusão) e limpeza de anotações técnicas; compatibilidade com a conclusão do atendimento; consulta do histórico em ordem cronológica decrescente com procedimentos e preços praticados; filtros opcionais; cliente sem atendimentos retornando lista vazia; rejeição de credenciais ausentes ou inválidas; e isolamento estrito entre cabeleireiras tanto na edição quanto na consulta do histórico.

### Key Entities

- **Atendimento** (domínio de Agenda): Registro de horário agendado ou realizado sob responsabilidade exclusiva de uma cabeleireira. Atributos relevantes nesta entrega: identificador, referência à cabeleireira proprietária, referência à cliente, data e hora, situação atual, valor total, anotações técnicas (texto livre longo, opcional) e coleção de itens de atendimento.
- **Item de Atendimento** (domínio de Agenda): Vínculo histórico entre um atendimento e um serviço do catálogo, preservando o preço praticado congelado no momento da realização; associado ao serviço para exibição de categoria e nome ou variação no histórico.
- **Registro de Histórico Técnico / Ficha Técnica da Cliente** (visão consolidada entre Agenda e Clientes): Visão cronológica somente-leitura composta por todos os atendimentos de uma cliente com seus respectivos procedimentos, preços praticados, valor total, situação e anotações técnicas.
- **Cliente** (domínio de Clientes): Pessoa atendida no salão, vinculada obrigatoriamente a uma cabeleireira proprietária; seu perfil serve como ponto de consulta do histórico técnico.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada que delimita a fronteira estrita de isolamento para edição de anotações técnicas e consulta de históricos de clientes.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das operações válidas de registro, edição (incluindo textos longos de múltiplas linhas) e limpeza de anotações técnicas em atendimentos próprios são persistidas e retornadas com o atendimento completo atualizado em menos de 1 segundo em condições normais de uso.
- **SC-002**: 100% das consultas ao histórico de clientes próprias retornam todos os atendimentos ordenados cronologicamente do mais recente para o mais antigo, com 0 divergências nos procedimentos exibidos, nos preços praticados individuais, no valor total e nas anotações técnicas em relação aos dados gravados.
- **SC-003**: 100% das consultas ao histórico de clientes próprias sem atendimentos registrados (ou sem correspondência aos filtros opcionais) retornam sucesso com lista vazia e 0 falhas internas inesperadas.
- **SC-004**: Em cenários automatizados com múltiplas profissionais independentes, 100% das tentativas de editar anotações técnicas ou consultar histórico de registros alheios retornam resposta uniforme de recurso inexistente ou indisponível, com 0 vazamentos de existência ou conteúdo e 0 alterações indevidas.
- **SC-005**: 100% das consultas de histórico com múltiplos atendimentos e vários procedimentos por atendimento concluem com carregamento consolidado em menos de 1 segundo em condições normais de uso, sem buscas repetitivas por registro.
- **SC-006**: 100% dos módulos funcionais permanecem com 0 dependências circulares entre domínios e 100% dos fluxos de erro previstos retornam respostas padronizadas sem detalhes técnicos internos e com 0 falhas internas inesperadas.

## Assumptions

- Esta especificação evolui diretamente a criação e listagem de atendimentos (`006-criacao-listagem-atendimentos` / `[S3-01]`), a vinculação de itens com preço praticado e valor total (`007-itens-atendimento-preco-praticado` / `[S3-02]`) e as transições de situação do atendimento (`008-transicoes-status-atendimento` / `[S3-03]`), reutilizando o mecanismo de autenticação e anti-enumeração estabelecido em `[S2-01]` e os padrões de isolamento de `[S2-02]`/`[S2-03]`.
- A edição de anotações técnicas pela operação dedicada é permitida em atendimentos pertencentes à cabeleireira autenticada independentemente da situação (`AGENDADO`, `CONCLUIDO` ou `CANCELADO`), permitindo anotações prévias de preparo, registro no atendimento e ajustes pós-atendimento sem jamais alterar situação, data e hora, cliente, itens ou valores financeiros.
- Adota-se uma distinção clara de intenção: na operação dedicada de edição de anotações técnicas, enviar valor nulo, vazio ou apenas espaços limpa explicitamente as anotações; já na operação de conclusão (`[S3-03]`), omitir o campo de anotações preserva eventuais anotações pré-existentes no atendimento.
- Clientes próprias inativadas logicamente permanecem consultáveis no histórico técnico para preservar a rastreabilidade profissional e jurídica do salão.
- Por padrão, a consulta do histórico retorna todos os atendimentos da cliente em ordem cronológica decrescente (sem paginação obrigatória nesta etapa), com filtros opcionais prontos para consumo pelo perfil e modal de cliente no aplicativo (`[S5-04]`).
- A definição exata de nomes de rotas, códigos de resposta de protocolo, contratos de entrada/saída, estratégia de consulta consolidada e forma de integração sem dependências circulares entre os domínios de Clientes e Agenda será detalhada durante a etapa de planejamento técnico (`/speckit.plan`).
- Não há limite arbitrário baixo imposto ao texto livre de anotações técnicas, garantindo espaço confortável para fórmulas detalhadas de coloração, misturas, oxigenadas, tempos de pausa e recomendações para próximos atendimentos.
