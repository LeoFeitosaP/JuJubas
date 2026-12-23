# Feature Specification: Transições de Situação do Atendimento na Agenda com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-23  
**Status**: Draft  
**Input**: User description: "Implementar o card [S3-03] — Transições de Situação do Atendimento (AGENDADO para CONCLUIDO ou CANCELADO) com isolamento de domínio por cabeleireira no projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Conclusão de Atendimento Agendado com Registro Opcional de Anotações Técnicas (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero concluir um atendimento que esteja na situação `AGENDADO` e, opcionalmente, registrar naquele mesmo momento as anotações técnicas do procedimento realizado, para formalizar que o atendimento aconteceu e disponibilizá-lo corretamente como base para a apuração financeira (divisão 60%/40%), os alertas de recorrência e o histórico técnico da cliente.

**Why this priority**: A conclusão é o marco de negócio que transforma um horário previsto em receita apurável e em histórico efetivamente realizado. Sem esse fluxo controlado, nenhum atendimento pode entrar com segurança no fechamento financeiro nem nos alertas de retorno.

**Independent Test**: Pode ser testada de forma independente concluindo atendimentos próprios na situação `AGENDADO` — tanto sem informar anotações técnicas (ou sem corpo de entrada) quanto informando anotações técnicas — e verificando que a situação passa para `CONCLUIDO`, que as anotações (quando enviadas) são persistidas, e que a data e hora, a cliente, todos os itens, os preços praticados e o valor total permanecem integralmente preservados nas respostas e em consultas posteriores.

**Acceptance Scenarios**:

1. **Given** um atendimento próprio na situação `AGENDADO`, com itens de serviço vinculados, preços praticados e valor total já calculado, **When** a cabeleireira autenticada solicita a conclusão do atendimento sem enviar anotações técnicas (ou sem corpo de entrada opcional), **Then** o sistema altera atomicamente a situação do atendimento para `CONCLUIDO`, preserva integralmente data e hora, cliente, todos os itens, preços praticados e valor total, mantém as anotações técnicas vazias (ou inalteradas) e retorna a representação estruturada completa e atualizada do atendimento.
2. **Given** um atendimento próprio na situação `AGENDADO`, **When** a cabeleireira autenticada solicita a conclusão enviando anotações técnicas (por exemplo, fórmula de coloração ou observações pós-atendimento), **Then** o sistema grava atomicamente a situação `CONCLUIDO` junto com as anotações técnicas informadas, preserva todos os itens, preços praticados e valor total, e retorna a representação estruturada completa e atualizada do atendimento contendo as anotações registradas.
3. **Given** um atendimento próprio na situação `AGENDADO` cuja cliente ou algum serviço vinculado foi inativado logicamente ou teve o preço padrão reajustado no catálogo após o agendamento, **When** a cabeleireira solicita a conclusão do atendimento, **Then** a transição para `CONCLUIDO` ocorre normalmente e os itens históricos, seus preços praticados originais e o valor total permanecem inalterados.
4. **Given** um atendimento recém-concluído, **When** a cabeleireira consulta novamente a listagem da agenda ou o detalhamento individual desse atendimento, **Then** ambos exibem a situação `CONCLUIDO`, as anotações técnicas gravadas (se houver) e os valores e itens originais preservados.

---

### User Story 2 - Cancelamento de Atendimento Agendado (Priority: P1)

Como cabeleireira, quero cancelar um atendimento que esteja na situação `AGENDADO` quando a cliente desistir ou não comparecer, para manter a rastreabilidade histórica da minha agenda sem que horários cancelados entrem na apuração financeira ou nos alertas de recorrência.

**Why this priority**: Cancelamentos fazem parte da rotina diária do salão. Registrar o cancelamento explicitamente como `CANCELADO` evita distorções no faturamento, impede cobrança ou retorno indevido e mantém o histórico de atendimentos confiável.

**Independent Test**: Pode ser testada de forma independente cancelando um atendimento próprio na situação `AGENDADO` e verificando que a situação é alterada para `CANCELADO`, que todos os dados originais (data e hora, cliente, itens, preços praticados e valor total) permanecem preservados e que consultas posteriores distinguem claramente atendimentos `CANCELADO` dos `AGENDADO` e `CONCLUIDO`.

**Acceptance Scenarios**:

1. **Given** um atendimento próprio na situação `AGENDADO`, **When** a cabeleireira autenticada solicita o cancelamento do atendimento, **Then** o sistema altera atomicamente a situação para `CANCELADO`, preserva integralmente data e hora, cliente, todos os itens, preços praticados e valor total (além de eventuais dados pré-existentes), e retorna a representação estruturada completa e atualizada do atendimento.
2. **Given** um atendimento próprio na situação `AGENDADO` cuja cliente ou algum serviço vinculado tenha sido inativado logicamente após o agendamento, **When** a cabeleireira solicita o cancelamento do atendimento, **Then** a transição para `CANCELADO` é concluída normalmente, preservando todo o histórico original.
3. **Given** atendimentos próprios nas situações `AGENDADO`, `CONCLUIDO` e `CANCELADO`, **When** a cabeleireira consulta a listagem da agenda ou o detalhamento individual, **Then** cada registro exibe fielmente sua respectiva situação, permitindo distinguir claramente atendimentos cancelados dos agendados e concluídos.

---

### User Story 3 - Bloqueio Estrito de Transições Inválidas da Máquina de Estados (Priority: P1)

Como responsável pelas regras de negócio do salão, quero garantir que um atendimento encerrado (`CONCLUIDO` ou `CANCELADO`) não possa sofrer novas transições, reversões ou repetições, para preservar a integridade do histórico operacional, da ficha técnica e da apuração financeira.

**Why this priority**: Permitir reabrir, reverter ou repetir transições em atendimentos finalizados comprometeria a consistência do fechamento financeiro (60%/40%), dos alertas de recorrência e do histórico técnico das clientes.

**Independent Test**: Pode ser testada de forma independente colocando atendimentos próprios nos estados finais `CONCLUIDO` e `CANCELADO` e tentando executar operações de conclusão e cancelamento sobre cada um deles, confirmando que todas são rejeitadas com resposta clara e padronizada de conflito de regra de negócio e que nenhum dado armazenado é alterado.

**Acceptance Scenarios**:

1. **Given** um atendimento próprio já na situação `CONCLUIDO`, **When** a cabeleireira tenta cancelá-lo (`CONCLUIDO` → `CANCELADO`), **Then** o sistema rejeita a operação com resposta clara e padronizada de conflito de regra de negócio, mantendo a situação `CONCLUIDO`, as anotações técnicas, os itens, os preços praticados e o valor total inalterados.
2. **Given** um atendimento próprio já na situação `CONCLUIDO` (com ou sem anotações técnicas pré-existentes), **When** a cabeleireira tenta concluí-lo novamente (`CONCLUIDO` → `CONCLUIDO`, com ou sem novas anotações técnicas), **Then** o sistema rejeita a operação com resposta clara e padronizada de conflito de regra de negócio, mantendo o registro e eventuais anotações técnicas pré-existentes completamente intactos.
3. **Given** um atendimento próprio já na situação `CANCELADO`, **When** a cabeleireira tenta concluí-lo (`CANCELADO` → `CONCLUIDO`, com ou sem anotações técnicas), **Then** o sistema rejeita a operação com resposta clara e padronizada de conflito de regra de negócio, mantendo a situação `CANCELADO` e sem gravar anotações técnicas.
4. **Given** um atendimento próprio já na situação `CANCELADO`, **When** a cabeleireira tenta cancelá-lo novamente (`CANCELADO` → `CANCELADO`), **Then** o sistema rejeita a operação com resposta clara e padronizada de conflito de regra de negócio, mantendo o registro completamente intacto.
5. **Given** um atendimento próprio em qualquer estado final (`CONCLUIDO` ou `CANCELADO`), **When** qualquer tentativa busca reverter a situação para `AGENDADO` (`CONCLUIDO` → `AGENDADO` ou `CANCELADO` → `AGENDADO`) ou forçar uma situação arbitrária fora das transições permitidas, **Then** o sistema não oferece operação de reversão e impede a alteração, mantendo o atendimento no seu estado final original.

---

### User Story 4 - Isolamento Estrito de Domínio e Segurança nas Transições de Situação (Priority: P1)

Como cabeleireira proprietária da minha agenda, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam concluir ou cancelar atendimentos e de que nenhuma outra profissional consiga alterar a situação ou inferir a existência ou o estado dos meus atendimentos.

**Why this priority**: O isolamento entre contas profissionais e a proteção de toda mutação por credencial válida são princípios invioláveis de segurança e privacidade da plataforma.

**Independent Test**: Pode ser testada de forma independente enviando solicitações de conclusão e cancelamento sem credencial ou com credencial inválida/adulterada/expirada, além de simular duas profissionais distintas (Profissional A e Profissional B) tentando concluir ou cancelar atendimentos uma da outra (em diferentes situações) e tentando transitar identificadores inexistentes.

**Acceptance Scenarios**:

1. **Given** qualquer operação de conclusão ou cancelamento de atendimento, **When** uma solicitação é enviada sem credencial autenticada, com formato inválido, adulterada ou expirada, **Then** o sistema bloqueia imediatamente a operação antes de executar qualquer regra de negócio ou alterar registros.
2. **Given** um atendimento pertencente à Profissional B (esteja ele em `AGENDADO`, `CONCLUIDO` ou `CANCELADO`), **When** a Profissional A tenta concluí-lo ou cancelá-lo, **Then** o sistema bloqueia a operação com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração), sem revelar a existência ou a situação atual do atendimento da Profissional B e mantendo o registro alheio completamente inalterado.
3. **Given** um identificador de atendimento inexistente, **When** uma cabeleireira autenticada tenta concluí-lo ou cancelá-lo, **Then** o sistema retorna exatamente a mesma resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada, sem alterações no armazenamento.

---

### Edge Cases

- **Conclusão sem entrada opcional ou com anotações nulas**: a operação de conclusão deve funcionar normalmente quando nenhum corpo opcional é enviado, quando o campo de anotações técnicas é omitido ou quando seu valor é nulo, mantendo as anotações técnicas vazias (ou inalteradas).
- **Anotações técnicas contendo apenas espaços em branco**: quando enviadas no ato da conclusão, strings vazias ou compostas exclusivamente por espaços em branco devem ser normalizadas de forma consistente como ausência de anotação (vazio/nulo), sem impedir a conclusão do atendimento.
- **Tentativa de reconcluir atendimento já `CONCLUIDO` com novas anotações técnicas**: deve ser rejeitada como conflito de regra de negócio, sem sobrescrever nem complementar as anotações técnicas previamente registradas.
- **Precedência da verificação de propriedade sobre a máquina de estados**: ao receber uma tentativa de transição sobre um atendimento `CONCLUIDO` ou `CANCELADO` pertencente a outra cabeleireira, o sistema deve responder de forma uniforme como recurso inexistente ou indisponível (anti-enumeração), e nunca como conflito de transição de estado, impedindo a descoberta do estado de atendimentos alheios.
- **Preservação integral de itens e valores em transições válidas e inválidas**: concluir ou cancelar um atendimento (ou falhar ao tentar fazê-lo) jamais pode recalcular preços a partir do catálogo vigente, remover itens, alterar o preço praticado individual ou modificar o valor total gravado.
- **Cliente ou serviço inativado ou reajustado após o agendamento**: alterações cadastrais posteriores na carteira de clientes ou no catálogo de serviços não podem bloquear a conclusão nem o cancelamento de atendimentos que já estão `AGENDADO`.
- **Conclusão ou cancelamento em datas passadas ou futuras**: a validade da transição depende exclusivamente da propriedade do registro e da situação atual `AGENDADO`, permitindo concluir antecipadamente ou registrar conclusões e cancelamentos retroativos na rotina do salão.
- **Entrada malformada ou identificador inválido**: identificadores fora do formato esperado ou estruturas de entrada ilegíveis devem ser rejeitados com resposta clara e padronizada de erro de validação de entrada, sem expor detalhes técnicos internos e sem gerar falhas internas inesperadas.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar uma operação dedicada de conclusão de atendimento que transita um atendimento próprio da situação `AGENDADO` para `CONCLUIDO` e retorna a representação estruturada completa e atualizada do atendimento.
- **FR-002**: A operação de conclusão DEVE aceitar, de forma opcional, o envio de anotações técnicas no ato da conclusão, suportando entrada ausente, campo omitido, valor nulo, texto vazio ou composto apenas por espaços (normalizado como ausência de anotação) e texto preenchido persistido atomicamente junto à mudança para `CONCLUIDO`, mantendo compatibilidade direta com o fluxo pós-atendimento e a ficha técnica (`[S3-04]`).
- **FR-003**: O sistema DEVE disponibilizar uma operação dedicada de cancelamento de atendimento que transita um atendimento próprio da situação `AGENDADO` para `CANCELADO` e retorna a representação estruturada completa e atualizada do atendimento.
- **FR-004**: O sistema DEVE impor uma máquina de estados estrita para o ciclo de vida do atendimento, permitindo exclusivamente as transições `AGENDADO` → `CONCLUIDO` e `AGENDADO` → `CANCELADO`, tratando `CONCLUIDO` e `CANCELADO` como estados finais e imutáveis.
- **FR-005**: O sistema DEVE rejeitar explicitamente todas as transições inválidas (`CONCLUIDO` → `CANCELADO`, `CONCLUIDO` → `AGENDADO`, `CONCLUIDO` → `CONCLUIDO`, `CANCELADO` → `CONCLUIDO`, `CANCELADO` → `AGENDADO` e `CANCELADO` → `CANCELADO`) com resposta clara e padronizada de conflito de regra de negócio — distinta dos erros de validação de entrada e dos erros de recurso inexistente ou indisponível — garantindo que nenhum dado armazenado seja alterado.
- **FR-006**: O sistema DEVE exigir credencial autenticada válida em todas as operações de transição de situação, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio, e resolvendo a identidade da cabeleireira exclusivamente a partir do contexto único de identidade do domínio de Acesso/Conta.
- **FR-007**: O sistema DEVE aplicar isolamento estrito de domínio com precedência sobre a validação de transição: ao processar uma conclusão ou cancelamento, DEVE primeiro verificar se o atendimento existe e pertence à cabeleireira autenticada e, caso não exista ou pertença a outra profissional (independentemente da situação atual do registro alheio), DEVE responder uniformemente como recurso inexistente ou indisponível no escopo da conta autenticada (anti-enumeração), sem alterar nenhum registro.
- **FR-008**: As transições de situação DEVEM preservar integralmente a data e hora, a cliente vinculada, todos os itens de atendimento, o preço praticado de cada item e o valor total do atendimento, sem depender da situação ativa ou dos preços atuais do catálogo de serviços ou da carteira de clientes.
- **FR-009**: A atualização da situação do atendimento (bem como a gravação das anotações técnicas opcionais no ato da conclusão) DEVE ocorrer em uma única unidade atômica de gravação, impedindo alterações parciais em caso de falha.
- **FR-010**: Todas as operações de transição DEVEM utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência, retornando na saída os dados atualizados completos do atendimento (identificador, data e hora, situação, valor total, anotações técnicas, dados resumidos da cliente e lista determinística de itens de atendimento com seus respectivos preços praticados).
- **FR-011**: O sistema DEVE tratar de forma global e padronizada todos os cenários de erro previstos (credenciais ausentes ou inválidas, entradas malformadas ou identificadores inválidos, recurso inexistente ou indisponível e conflito de transição de estado), sem expor detalhes técnicos internos e sem produzir falhas internas inesperadas.
- **FR-012**: Todas as regras da máquina de estados, operações de transição, estruturas dedicadas de entrada e saída, erros de domínio de conflito de transição e testes automatizados espelhados DEVEM permanecer encapsulados no domínio de Agenda, reutilizando os estados de ciclo de vida já definidos (`AGENDADO`, `CONCLUIDO`, `CANCELADO`), o mecanismo centralizado de resolução da profissional autenticada do domínio de Acesso/Conta e preservando integralmente a separação modular dos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro).
- **FR-013**: A entrega DEVE incluir verificação automatizada cobrindo as transições válidas (`AGENDADO` → `CONCLUIDO` com e sem anotações técnicas e `AGENDADO` → `CANCELADO`), todas as transições inválidas a partir de `CONCLUIDO` e `CANCELADO`, tentativas sobre atendimento inexistente, tentativas de acesso cruzado entre cabeleireiras (inclusive contra atendimentos alheios já finalizados), tentativas sem credencial válida e preservação integral dos itens, preços praticados e valor total.

### Key Entities

- **Atendimento** (domínio de Agenda): Registro de horário agendado ou realizado sob responsabilidade exclusiva de uma cabeleireira. Atributos relevantes nesta entrega: identificador, referência à usuária proprietária, referência à cliente, data e hora, situação atual, valor total, anotações técnicas (opcionais, podendo ser registradas na conclusão) e coleção de itens de atendimento.
- **Situação do Atendimento** (domínio de Agenda): Conjunto fechado de estados do ciclo de vida do atendimento — `AGENDADO` (estado inicial único, único apto a transitar), `CONCLUIDO` (estado final que habilita apuração financeira e alertas de recorrência) e `CANCELADO` (estado final sem efeito financeiro ou de recorrência).
- **Item de Atendimento** (domínio de Agenda): Vínculo histórico entre atendimento e serviço do catálogo com seu preço praticado congelado; permanece completamente imutável durante as transições de situação.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada que delimita a fronteira estrita de isolamento para qualquer transição de situação.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das solicitações válidas de conclusão (com ou sem anotações técnicas) e de cancelamento de atendimentos próprios na situação `AGENDADO` são persistidas atomicamente e retornam o atendimento atualizado em menos de 1 segundo em condições normais de uso.
- **SC-002**: 100% das tentativas de transição inválida a partir de `CONCLUIDO` ou `CANCELADO` (incluindo repetições de estado final e tentativas de reversão para `AGENDADO`) são bloqueadas com resposta clara e padronizada de conflito de regra de negócio e 0 alterações em dados armazenados.
- **SC-003**: Em 100% das transições válidas e inválidas, a quantidade de itens, cada preço praticado individual e o valor total do atendimento permanecem com 0 divergências em relação aos valores gravados no momento da criação.
- **SC-004**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das tentativas de concluir ou cancelar atendimentos de outra profissional (em qualquer situação) e de identificadores inexistentes retornam resposta uniforme de recurso inexistente ou indisponível, com 0 vazamentos de existência ou estado e 0 alterações indevidas em registros alheios.
- **SC-005**: 100% das solicitações sem credencial válida são bloqueadas antes de alcançar qualquer regra de negócio, e 100% dos fluxos de erro previstos produzem respostas padronizadas com 0 falhas internas inesperadas.

## Assumptions

- Esta especificação evolui diretamente a criação, listagem e detalhamento de atendimentos entregues em `006-criacao-listagem-atendimentos` (`[S3-01]`) e a vinculação atômica de itens com preço praticado e valor total consolidada em `007-itens-atendimento-preco-praticado` (`[S3-02]`), reutilizando a política de autenticação e anti-enumeração de `[S2-01]` e os padrões de isolamento de `[S2-02]`/`[S2-03]`.
- Como o domínio de Agenda ainda não possui uma operação unificada de alteração de situação, esta especificação adota operações dedicadas e explícitas de conclusão e de cancelamento de atendimento, alinhadas diretamente às intenções de negócio do salão.
- Conflitos de máquina de estados (tentar concluir/cancelar um atendimento que não está em `AGENDADO`) são categorizados como conflito de regra de negócio, distintos tanto de erros de entrada inválida quanto da resposta uniforme de recurso inexistente ou indisponível usada para proteger o isolamento entre contas.
- A verificação de propriedade do atendimento ocorre sempre antes da verificação de transição de estado, garantindo que nenhuma cabeleireira possa descobrir se um atendimento de outra profissional está `AGENDADO`, `CONCLUIDO` ou `CANCELADO`.
- O envio de anotações técnicas na conclusão é opcional e compatível com a evolução do card `[S3-04]`; a edição posterior isolada de anotações técnicas e a consulta do histórico técnico cronológico por cliente pertencem ao escopo do card `[S3-04]`.
- Não há restrição de janela de horário (antes ou depois da data e hora agendadas) para concluir ou cancelar um atendimento `AGENDADO`, atendendo tanto conclusões antecipadas quanto baixas e cancelamentos retroativos na rotina do salão.
- O consumo efetivo dos atendimentos `CONCLUIDO` para cálculo de divisão financeira (60%/40%) e alertas de retorno pendente pertence aos módulos da Semana 4 e está fora do escopo desta entrega, que garante a confiabilidade do estado final que alimentará esses cálculos.
- Caso o valor de anotações técnicas seja enviado na conclusão com apenas espaços em branco, assume-se normalização para vazio/nulo, evitando poluição do histórico técnico com textos sem conteúdo útil.
