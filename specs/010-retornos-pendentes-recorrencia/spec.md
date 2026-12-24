# Feature Specification: Consulta de Retornos Pendentes (Alertas de Recorrência) com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-24  
**Status**: Draft  
**Input**: User description: "Implementar o card [S4-01] — Consulta de Retornos Pendentes (Alertas de Recorrência) com isolamento de domínio por cabeleireira no projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Identificação e Priorização de Clientes com Retorno Pendente no Painel Inicial (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero consultar no painel inicial a lista das minhas clientes ativas que já atingiram ou ultrapassaram o prazo de retorno de algum serviço recorrente concluído e que ainda não possuem um novo agendamento futuro, ordenada do caso mais atrasado para o mais recente, para priorizar meu contato de reativação de forma rápida e organizada.

**Why this priority**: O alerta passivo de recorrência transforma o histórico de atendimentos em uma ferramenta ativa de retenção e faturamento do salão, permitindo à cabeleireira identificar em segundos quem precisa ser convidada para retornar.

**Independent Test**: Pode ser testada de forma independente cadastrando clientes ativas com atendimentos concluídos de serviços recorrentes em datas variadas (vencidos há mais tempo, vencidos hoje e ainda dentro do prazo) e sem agendamentos futuros, verificando a presença apenas das clientes elegíveis, a completude das informações exibidas, a ordenação por atraso decrescente e o retorno de lista vazia quando não houver pendências.

**Acceptance Scenarios**:

1. **Given** uma cliente ativa própria com atendimento na situação `CONCLUIDO` contendo serviço com prazo de recorrência maior que zero, cuja data prevista de retorno (`data do último atendimento + dias de recorrência`) seja anterior ou igual à data atual, e sem nenhum agendamento futuro, **When** a cabeleireira consulta a lista de retornos pendentes, **Then** o sistema inclui a cliente na resposta com seus dados cadastrais de contato (identificador, nome e telefone), os dados do serviço de referência (identificador, categoria, nome ou variação e dias de recorrência) e as datas e métricas de apoio (data do último atendimento concluído, data prevista de retorno e dias em atraso — sendo `0` quando vence exatamente na data atual).
2. **Given** múltiplas clientes ativas próprias com retornos pendentes em diferentes níveis de atraso, **When** a cabeleireira consulta a lista de retornos pendentes, **Then** o sistema ordena os resultados de forma acionável do retorno mais atrasado (maior quantidade de dias em atraso) para o mais recente (menor atraso ou vencendo hoje), aplicando desempate determinístico por nome da cliente em ordem alfabética e menor identificador da cliente.
3. **Given** nenhuma cliente ativa própria atendendo aos critérios de retorno pendente, **When** a cabeleireira consulta a lista de retornos pendentes, **Then** o sistema responde com sucesso retornando uma lista vazia.
4. **Given** uma cliente ativa própria cujo último atendimento `CONCLUIDO` de um serviço recorrente ocorreu recentemente, de modo que sua data prevista de retorno ainda está no futuro (`> data atual`), **When** a cabeleireira consulta a lista de retornos pendentes, **Then** essa cliente não aparece na lista.

---

### User Story 2 - Exclusão de Falsos Positivos e Consolidação de Elegibilidade por Cliente (Priority: P1)

Como cabeleireira, quero que a lista de retornos pendentes considere exclusivamente procedimentos realmente concluídos com recorrência configurada, ignore clientes que já remarcaram um novo horário e consolide no máximo um alerta por cliente, para confiar nos avisos do painel inicial sem duplicidades nem abordagens constrangedoras a quem já tem atendimento marcado.

**Why this priority**: Alertas ruidosos ou duplicados reduzem a confiança no sistema e geram retrabalho no contato com as clientes. Garantir alta precisão nos critérios de elegibilidade é essencial para o uso diário real.

**Independent Test**: Pode ser testada de forma independente criando cenários combinados para clientes próprias: cliente com atendimento concluído vencido mas com novo agendamento futuro; cliente apenas com atendimentos agendados ou cancelados; cliente com serviço concluído sem recorrência; cliente que repetiu o mesmo serviço recentemente; e cliente com dois serviços recorrentes distintos já vencidos — confirmando zero falsos positivos e ausência de cartões duplicados.

**Acceptance Scenarios**:

1. **Given** uma cliente ativa própria que possui um atendimento `CONCLUIDO` elegível para retorno, mas também possui um atendimento na situação `AGENDADO` com data a partir da data atual (hoje ou futura), **When** a cabeleireira consulta a lista de retornos pendentes, **Then** essa cliente é excluída da lista de pendências.
2. **Given** uma cliente ativa própria que possui apenas atendimentos na situação `AGENDADO` ou `CANCELADO` (sem nenhum atendimento `CONCLUIDO` de serviço com recorrência), **When** a cabeleireira consulta a lista de retornos pendentes, **Then** essa cliente não aparece na lista.
3. **Given** uma cliente ativa própria cujo atendimento `CONCLUIDO` contém exclusivamente serviços sem prazo de recorrência configurado, **When** a cabeleireira consulta a lista de retornos pendentes, **Then** essa cliente não aparece na lista.
4. **Given** uma cliente ativa própria que concluiu o mesmo serviço recorrente duas vezes (uma data antiga já vencida e uma data mais recente cuja previsão de retorno ainda está no futuro), **When** a cabeleireira consulta a lista de retornos pendentes, **Then** o sistema avalia apenas a conclusão mais recente daquele serviço e não exibe a cliente como pendente.
5. **Given** uma cliente ativa própria com múltiplos serviços recorrentes distintos vencidos (no mesmo atendimento ou em atendimentos anteriores) e sem agendamento futuro, **When** a cabeleireira consulta a lista de retornos pendentes, **Then** a cliente aparece uma única vez na lista, representada pelo serviço de retorno mais urgente (data prevista mais antiga; em empate, data do último atendimento mais recente e menor identificador de serviço).

---

### User Story 3 - Isolamento Estrito de Domínio e Segurança na Consulta de Retornos Pendentes (Priority: P1)

Como cabeleireira proprietária da minha carteira de clientes e agenda, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam consultar os retornos pendentes e de que meus dados, clientes e agendamentos nunca apareçam nem interfiram nos alertas de outra profissional.

**Why this priority**: Os alertas exibem nomes, telefones e histórico de serviços das clientes. O isolamento estrito por conta profissional e o bloqueio de acessos não autenticados são princípios inegociáveis de privacidade e segurança do Software da Juju.

**Independent Test**: Pode ser testada de forma independente enviando solicitações sem credencial autenticada ou com credencial inválida, adulterada ou expirada, além de operar com duas profissionais independentes (Profissional A e Profissional B) possuindo clientes em atraso e agendamentos futuros simultâneos, verificando bloqueio imediato para acessos inválidos e isolamento completo dos resultados entre contas.

**Acceptance Scenarios**:

1. **Given** a consulta de retornos pendentes, **When** uma solicitação é enviada sem credencial autenticada ou com credencial malformada, adulterada ou expirada, **Then** o sistema bloqueia imediatamente o acesso antes de executar qualquer regra de negócio ou consultar dados.
2. **Given** a Profissional A e a Profissional B, ambas possuindo clientes ativas com serviços recorrentes vencidos e sem agendamento futuro, **When** a Profissional A consulta seus retornos pendentes, **Then** o sistema retorna exclusivamente as clientes pertencentes à Profissional A, sem revelar nenhum dado da Profissional B.
3. **Given** a Profissional A com clientes em atraso e a Profissional B possuindo agendamentos futuros em sua própria conta, **When** a Profissional A consulta seus retornos pendentes, **Then** nenhum agendamento ou registro pertencente à Profissional B interfere na apuração ou supressão dos alertas da Profissional A.
4. **Given** a Profissional A sem nenhuma cliente pendente e a Profissional B com diversas clientes em atraso, **When** a Profissional A consulta seus retornos pendentes, **Then** o sistema responde com sucesso retornando uma lista vazia.

---

### Edge Cases

- **Retorno vencendo exatamente na data atual**: quando `data prevista de retorno == hoje`, a cliente já é considerada elegível para alerta e aparece na lista com `0` dias em atraso.
- **Agendamento futuro no mesmo dia vs. agendamento abandonado no passado**: um atendimento `AGENDADO` marcado a partir de hoje (inclusive em horário posterior no mesmo dia) suprime o alerta por indicar remarcação ativa; já um registro `AGENDADO` antigo deixado sem conclusão em data anterior a hoje não deve mascarar um retorno real em atraso.
- **Cliente inativada logicamente**: clientes com cadastro inativado pela profissional não geram alertas proativos de retorno no painel inicial.
- **Serviço inativado ou reajustado no catálogo após o atendimento**: se um serviço com recorrência configurada foi posteriormente inativado no catálogo ou teve seu preço padrão alterado, a cliente ativa que concluiu esse serviço continua sendo monitorada para retorno utilizando a recorrência cadastrada do serviço.
- **Atendimento concluído sem serviços recorrentes após um serviço recorrente anterior**: se a cliente concluiu um serviço recorrente já vencido e, em data posterior, realizou apenas um serviço avulso sem recorrência, o serviço recorrente anterior sem repetição nem agendamento futuro continua elegível para alerta.
- **Empate de dias em atraso ou de urgência entre serviços**: na seleção do serviço de referência de uma mesma cliente, desempatar pela data prevista de retorno mais antiga, seguida da data do último atendimento mais recente e do menor identificador de serviço; na ordenação final entre clientes, desempatar pela maior quantidade de dias em atraso, seguida do nome da cliente em ordem alfabética e do menor identificador da cliente.
- **Telefone com formatação diversa**: o telefone cadastrado da cliente deve ser retornado de forma íntegra para permitir que o painel inicial monte o atalho de contato direto com a cliente sem custos adicionais.
- **Volume elevado de atendimentos históricos**: a apuração deve ocorrer de forma consolidada e eficiente, evitando buscas repetitivas por cliente ou por item.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar uma consulta dedicada de retornos pendentes para o painel inicial da cabeleireira autenticada.
- **FR-002**: A regra de elegibilidade DEVE considerar exclusivamente atendimentos na situação `CONCLUIDO` (ignorando atendimentos `AGENDADO` e `CANCELADO`) como base do último procedimento realizado.
- **FR-003**: A regra de elegibilidade DEVE considerar apenas serviços que possuam prazo de recorrência (`dias_recorrencia`) definido e estritamente maior que zero.
- **FR-004**: O sistema DEVE calcular a elegibilidade com base na data do último atendimento concluído de cada serviço recorrente por cliente ativa, considerando pendente todo caso em que `data do último atendimento + dias de recorrência <= data atual`.
- **FR-005**: O sistema DEVE excluir da lista de retornos pendentes qualquer cliente que possua pelo menos um atendimento na situação `AGENDADO` com data a partir da data atual (hoje ou futura), evitando alertas para quem já remarcou.
- **FR-006**: O sistema DEVE consolidar o resultado para retornar no máximo um alerta por cliente; quando uma cliente possuir mais de um serviço recorrente elegível, DEVE selecionar deterministicamente o serviço de referência mais urgente (data prevista de retorno mais antiga; em empate, data do último atendimento mais recente e menor identificador de serviço).
- **FR-007**: Cada item retornado na lista DEVE conter os dados necessários para exibição no cartão do painel inicial e acionamento rápido de contato: dados da cliente (identificador, nome e telefone), dados do serviço de referência (identificador, categoria, nome ou variação e dias de recorrência) e datas/métricas de apoio (data do último atendimento concluído, data prevista de retorno e dias em atraso).
- **FR-008**: O sistema DEVE ordenar os resultados de forma acionável, do retorno mais atrasado para o mais recente (maior quantidade de dias em atraso primeiro), aplicando desempate determinístico por nome da cliente em ordem alfabética e menor identificador da cliente.
- **FR-009**: Quando não houver nenhuma cliente elegível para a cabeleireira autenticada, o sistema DEVE responder com sucesso retornando uma lista vazia.
- **FR-010**: A consulta DEVE exigir credencial autenticada válida, bloqueando imediatamente solicitações sem credencial ou com credencial inválida, adulterada ou expirada antes de executar qualquer regra de negócio, resolvendo a profissional exclusivamente pelo contexto centralizado do domínio de Acesso/Conta e filtrando todas as apurações explicitamente pela profissional autenticada (isolamento estrito de domínio).
- **FR-011**: A consulta DEVE utilizar exclusivamente estruturas dedicadas de saída desacopladas das entidades internas de persistência, com carregamento consolidado e tratamento global padronizado de erros, sem expor detalhes internos e sem gerar falhas internas inesperadas.
- **FR-012**: A organização interna DEVE preservar integralmente a separação modular dos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), sem introduzir dependências circulares entre domínios e posicionando a funcionalidade de forma coesa no domínio responsável pelos dados de atendimento e clientes.
- **FR-013**: A entrega DEVE incluir cobertura automatizada espelhando o domínio alterado (cobrindo elegibilidade por prazo e situação `CONCLUIDO`, exclusão por agendamento futuro e por ausência de recorrência, consolidação sem duplicatas por cliente, ordenação por atraso, lista vazia, bloqueio sem credencial válida e isolamento estrito entre cabeleireiras) e atualização da coleção versionada de verificação manual do projeto com os cenários de sucesso autenticado e bloqueio não autenticado, reutilizando as variáveis de ambiente existentes sem credenciais fixas.

### Key Entities

- **Alerta de Retorno Pendente** (visão consolidada somente-leitura): Representa uma cliente ativa elegível para reativação no painel inicial, agrupando identificador, nome e telefone da cliente; identificador, categoria, nome ou variação e dias de recorrência do serviço de referência mais urgente; data do último atendimento concluído, data prevista de retorno e dias em atraso.
- **Atendimento** (domínio de Agenda): Registro de horário agendado ou concluído sob responsabilidade exclusiva de uma cabeleireira, contendo referência à cliente, data e hora, situação (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) e itens de atendimento vinculados.
- **Item de Atendimento** (domínio de Agenda): Associação entre um atendimento e um serviço do catálogo que identifica os procedimentos efetivamente concluídos.
- **Serviço** (domínio de Catálogo): Procedimento oferecido pela profissional, contendo categoria, nome ou variação, situação ativa e prazo opcional de recorrência em dias (`dias_recorrencia`).
- **Cliente** (domínio de Clientes): Pessoa atendida no salão, vinculada obrigatoriamente a uma cabeleireira proprietária, contendo identificador, nome, telefone e indicador de cadastro ativo.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada que define a fronteira estrita de isolamento de todas as consultas de retorno pendente.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das clientes ativas com serviço recorrente concluído cujo prazo de retorno já foi atingido ou ultrapassado e sem agendamento futuro aparecem na lista com cálculo exato da data prevista de retorno e dos dias em atraso (0 divergências).
- **SC-002**: 0% de falsos positivos: nenhuma cliente com agendamento futuro, nenhum atendimento apenas agendado ou cancelado, nenhum serviço sem recorrência configurada, nenhuma cliente inativada e nenhuma cliente duplicada aparecem nos resultados.
- **SC-003**: 100% das consultas retornam os alertas ordenados de forma consistente do mais atrasado para o mais recente e respondem com sucesso trazendo lista vazia quando não há pendências, com 0 falhas internas inesperadas.
- **SC-004**: Em cenários automatizados com múltiplas profissionais independentes, 100% das consultas retornam exclusivamente clientes da profissional autenticada (0 vazamentos entre contas) e 100% das tentativas sem credencial válida são bloqueadas.
- **SC-005**: 100% das consultas concluem em menos de 1 segundo em condições normais de uso com histórico acumulado, permitindo à cabeleireira identificar e priorizar clientes para contato em poucos segundos ao abrir o painel inicial.
- **SC-006**: 100% dos domínios funcionais permanecem com 0 dependências circulares e 100% dos cenários da coleção versionada de validação manual executam conforme esperado sem credenciais fixas.

## Assumptions

- Esta especificação evolui diretamente os recursos entregues até a Semana 3 (`[S3-01]` a `[S3-04]`), reutilizando o mecanismo centralizado de autenticação e resolução da cabeleireira proprietária já estabelecido no projeto.
- A data de referência ("hoje") utiliza a data calendário corrente do ambiente de execução (no fuso horário padrão da aplicação) comparada à data calendário do atendimento concluído.
- Um agendamento futuro é caracterizado por qualquer atendimento na situação `AGENDADO` daquela mesma cliente e profissional com data a partir do início do dia corrente (`>= hoje`), garantindo que horários marcados para hoje ou datas futuras suprimam o alerta enquanto registros antigos deixados abertos no passado não ocultem retornos realmente em atraso.
- Cada cliente ativa aparece no máximo uma vez na lista de retornos pendentes, associada ao seu serviço recorrente mais urgente em atraso, evitando cartões redundantes no painel inicial.
- Clientes com cadastro inativado logicamente não aparecem nos alertas proativos de retorno; já serviços que possuam recorrência positiva permanecem elegíveis como base histórica de retorno mesmo que tenham sido alterados ou inativados posteriormente no catálogo.
- A definição exata da convenção de rota, dos formatos dos contratos de saída, da estratégia de consulta consolidada, da alocação entre os domínios de Agenda e Clientes sem dependências circulares e dos itens da coleção de validação manual será detalhada na fase de planejamento técnico (`/speckit.plan`).
