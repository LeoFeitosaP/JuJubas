# Feature Specification: Consulta de Aniversariantes do Dia e da Semana com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-24  
**Status**: Draft  
**Input**: User description: "Implementar o card [S4-02] — Consulta de Aniversariantes do Dia e da Semana com isolamento de domínio por cabeleireira no projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consulta de Aniversariantes do Dia no Painel Inicial (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero consultar no painel inicial a lista das minhas clientes ativas que fazem aniversário na data atual, independentemente do ano de nascimento, exibindo os dados essenciais de identificação e contato para parabenizá-las rapidamente sem custo adicional.

**Why this priority**: Lembrar do aniversário da cliente exatamente no dia fortalece o vínculo de fidelização, estimula agendamentos espontâneos e é o uso imediato esperado ao abrir o painel inicial do salão.

**Independent Test**: Pode ser testada de forma independente cadastrando clientes ativas próprias nascidas em diferentes anos com dia e mês iguais aos da data atual e clientes com datas distintas, verificando o retorno exato das aniversariantes do dia, o preenchimento completo dos dados de contato e do indicador de aniversário hoje, a ordenação determinística e a resposta vazia quando não houver aniversariantes.

**Acceptance Scenarios**:

1. **Given** clientes ativas pertencentes à cabeleireira autenticada nascidas em anos diferentes cujo dia e mês de nascimento coincidem com a data atual, **When** a cabeleireira consulta a visão diária de aniversariantes (ou omite o filtro de período), **Then** o sistema retorna todas essas clientes com identificador, nome, telefone íntegro para contato rápido, data de nascimento, referência de dia e mês do aniversário e indicador confirmando que o aniversário é hoje (`verdadeiro`).
2. **Given** clientes ativas próprias cuja data de nascimento possui dia ou mês diferente da data atual, **When** a cabeleireira consulta a visão diária de aniversariantes, **Then** essas clientes não aparecem na lista.
3. **Given** múltiplas clientes ativas próprias fazendo aniversário na data atual, **When** a cabeleireira consulta a visão diária, **Then** os resultados são ordenados de forma determinística pelo nome da cliente em ordem alfabética (ignorando diferenças entre maiúsculas e minúsculas), com desempate pelo menor identificador da cliente.
4. **Given** nenhuma cliente ativa própria fazendo aniversário na data atual, **When** a cabeleireira consulta a visão diária, **Then** o sistema responde com sucesso retornando uma lista vazia.

---

### User Story 2 - Consulta de Aniversariantes da Semana Corrente e Virada de Período (Priority: P1)

Como cabeleireira, quero alternar para a visão da semana corrente (janela móvel de 7 dias corridos, de hoje até hoje mais 6 dias) para visualizar antecipadamente todas as minhas clientes ativas que fazem aniversário no período, mesmo em viradas de mês ou de ano, podendo planejar mensagens e oferecer horários especiais com antecedência.

**Why this priority**: A visão semanal permite ação proativa de relacionamento e organização da agenda, evitando que aniversários de fim de semana, virada de mês ou virada de ano passem despercebidos.

**Independent Test**: Pode ser testada de forma independente configurando datas de nascimento distribuídas dentro e fora da janela de 7 dias (incluindo ontem, hoje, +6 dias, +7 dias e cenários de virada de mês e de dezembro para janeiro), validando a seleção exata por dia e mês, a ordenação cronológica real da ocorrência dentro da janela, a precisão do indicador de aniversário hoje, a rejeição de períodos inválidos e o retorno de lista vazia quando não houver ocorrências.

**Acceptance Scenarios**:

1. **Given** clientes ativas próprias com aniversário entre a data atual e 6 dias à frente (inclusive), nascidas em qualquer ano anterior, **When** a cabeleireira consulta a visão semanal de aniversariantes, **Then** o sistema retorna exclusivamente essas clientes em ordem cronológica de ocorrência na janela (aniversariantes de hoje primeiro, seguidas por amanhã até +6 dias), marcando corretamente o indicador de aniversário hoje (`verdadeiro` para hoje e `falso` para os demais dias da semana).
2. **Given** uma janela semanal que atravessa virada de mês (por exemplo, de 29 de janeiro a 4 de fevereiro) ou virada de ano (por exemplo, de 29 de dezembro a 4 de janeiro), com clientes aniversariando antes e depois da virada, **When** a cabeleireira consulta a visão semanal, **Then** todas as clientes da janela são incluídas e ordenadas cronologicamente conforme a proximidade real (datas de dezembro aparecendo antes das datas de janeiro).
3. **Given** clientes ativas próprias cujo aniversário ocorreu ontem (`hoje - 1`) ou ocorrerá daqui a 7 ou mais dias (`>= hoje + 7`), **When** a cabeleireira consulta a visão semanal, **Then** essas clientes não aparecem na lista.
4. **Given** uma solicitação contendo um filtro de período em branco ou não reconhecido, **When** o sistema valida o parâmetro informado, **Then** a consulta é rejeitada com erro de validação claro e padronizado, sem gerar falha interna inesperada.
5. **Given** nenhuma cliente ativa própria com aniversário dentro da janela de 7 dias, **When** a cabeleireira consulta a visão semanal, **Then** o sistema responde com sucesso retornando uma lista vazia.

---

### User Story 3 - Resiliência a Cadastros Incompletos, Clientes Inativas e Isolamento Estrito de Domínio (Priority: P1)

Como cabeleireira proprietária da minha carteira de clientes, quero ter a garantia absoluta de que clientes sem data de nascimento preenchida nunca quebrem a consulta, de que clientes inativadas não gerem alertas indevidos, de que acessos sem credencial válida sejam bloqueados imediatamente e de que nenhuma cliente de outra profissional apareça nas minhas listas.

**Why this priority**: A data de nascimento é um campo opcional no cadastro de clientes e o isolamento estrito de dados entre profissionais é um princípio inegociável de segurança, privacidade e confiabilidade do Software da Juju.

**Independent Test**: Pode ser testada de forma independente enviando consultas sem credencial ou com credencial inválida/adulterada/expirada, cadastrando clientes sem data de nascimento e clientes inativadas com aniversário na janela atual, e operando duas profissionais independentes (Profissional A e Profissional B) com aniversariantes simultâneas para validar ausência de erros e zero vazamento de dados entre contas.

**Acceptance Scenarios**:

1. **Given** a consulta de aniversariantes em qualquer visão, **When** uma solicitação é enviada sem credencial autenticada ou com credencial malformada, adulterada ou expirada, **Then** o sistema bloqueia imediatamente o acesso antes de executar qualquer regra de negócio ou acessar dados.
2. **Given** a Profissional A e a Profissional B possuindo clientes ativas aniversariando hoje e na semana corrente, **When** a Profissional A consulta a visão diária ou semanal, **Then** o sistema retorna exclusivamente as clientes pertencentes à Profissional A, sem revelar nenhum dado da Profissional B.
3. **Given** clientes ativas da Profissional A com data de nascimento ausente misturadas com clientes elegíveis para o período, **When** a Profissional A consulta a visão diária ou semanal, **Then** as clientes sem data de nascimento são ignoradas silenciosamente sem gerar erro e as demais clientes elegíveis são retornadas normalmente.
4. **Given** uma cliente pertencente à Profissional A cuja data de nascimento coincide com o período consultado, mas que foi inativada logicamente, **When** a Profissional A consulta a visão diária ou semanal, **Then** essa cliente não aparece na lista.

---

### Edge Cases

- **Data de nascimento ausente**: clientes cadastradas sem `data_nascimento` devem ser ignoradas silenciosamente em ambas as visões, sem provocar erro de referência nula ou falha inesperada.
- **Clientes inativadas logicamente**: clientes com cadastro desativado pela profissional não aparecem nas listas de aniversariantes do dia nem da semana, mesmo que dia e mês coincidam com a janela consultada.
- **Virada de ano**: em consultas realizadas no final de dezembro (entre 26 e 31 de dezembro), a janela de 7 dias atravessa para os primeiros dias de janeiro; a ordenação deve respeitar a ordem cronológica real da ocorrência (`29/12`, `30/12`, `31/12`, `01/01`, `02/01`), nunca colocando janeiro antes de dezembro.
- **Virada de mês com durações distintas**: a janela semanal deve funcionar com precisão em meses de 28, 29, 30 e 31 dias (incluindo transição de fevereiro em anos bissextos e não bissextos).
- **Aniversariantes de 29 de fevereiro**: em anos bissextos, clientes nascidas em 29 de fevereiro devem aparecer normalmente quando o dia 29 de fevereiro estiver na janela consultada; em anos não bissextos, a comparação estrita por dia e mês deve ignorar ou tratar o registro com segurança, sem jamais provocar erro de interpretação de data ou falha em tempo de execução.
- **Filtro de período omitido vs. inválido**: quando omitido, o filtro assume a visão diária (`DIA`) por padrão; quando informado em branco ou com valor desconhecido, deve resultar em erro claro de validação. Variações de caixa (como maiúsculas e minúsculas para os valores válidos) devem ser aceitas de maneira previsível conforme contrato definido na etapa de planejamento.
- **Empate na mesma data de aniversário**: quando múltiplas clientes aniversariam no mesmo dia e mês, o desempate deve ocorrer por ordem alfabética do nome (sem distinção entre maiúsculas e minúsculas) e, persistindo o empate, pelo menor identificador da cliente.
- **Formatação do telefone**: o telefone cadastrado deve ser retornado de forma íntegra para que o painel inicial consiga montar o atalho rápido de contato sem perdas de informação.
- **Carteira vazia ou sem aniversariantes**: quando a cabeleireira ainda não tem clientes cadastradas ou nenhuma faz aniversário no período, o sistema retorna sucesso com uma lista vazia.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar uma consulta dedicada de aniversariantes para a cabeleireira autenticada, suportando seleção de período entre visão do dia (`DIA`) e visão da semana (`SEMANA`), assumindo a visão do dia (`DIA`) como padrão quando o filtro não for informado.
- **FR-002**: Na visão diária (`DIA`), o sistema DEVE retornar todas as clientes ativas da profissional autenticada cujo dia e mês de nascimento coincidam com a data atual, ignorando completamente o ano de nascimento.
- **FR-003**: Na visão semanal (`SEMANA`), o sistema DEVE retornar todas as clientes ativas da profissional autenticada cujo dia e mês de nascimento caiam dentro da janela móvel de 7 dias corridos iniciada na data atual (`hoje` até `hoje + 6 dias`, inclusive), ignorando completamente o ano de nascimento e tratando corretamente viradas de mês e de ano.
- **FR-004**: O sistema DEVE ignorar silenciosamente todas as clientes sem data de nascimento preenchida (`data_nascimento` ausente), sem gerar erro nem interromper o retorno das demais clientes elegíveis.
- **FR-005**: O sistema DEVE excluir das listas de aniversariantes qualquer cliente que tenha sido inativada logicamente.
- **FR-006**: Cada item retornado pela consulta DEVE conter os dados necessários para exibição no painel inicial e ação rápida de contato: identificador da cliente, nome, telefone íntegro, data de nascimento, referência de dia e mês do aniversário e indicador sinalizando se o aniversário ocorre na data atual.
- **FR-007**: O sistema DEVE ordenar os resultados cronologicamente pela proximidade da ocorrência dentro da janela solicitada (de hoje até `hoje + 6 dias`, preservando datas de dezembro antes de datas de janeiro em viradas de ano), com desempate determinístico por nome da cliente em ordem alfabética (ignorando maiúsculas e minúsculas) e pelo menor identificador da cliente.
- **FR-008**: O sistema DEVE validar o parâmetro de período informado, rejeitando valores em branco ou não reconhecidos com erro de validação claro e padronizado, sem gerar falhas internas inesperadas.
- **FR-009**: Quando não houver nenhuma cliente elegível fazendo aniversário no período solicitado para a cabeleireira autenticada, o sistema DEVE responder com sucesso retornando uma lista vazia.
- **FR-010**: A consulta DEVE exigir credencial autenticada válida, bloqueando imediatamente solicitações sem credencial ou com credencial inválida, adulterada ou expirada antes de executar qualquer regra de negócio, resolvendo a profissional exclusivamente a partir do contexto centralizado do domínio de Acesso/Conta e filtrando todas as consultas pela profissional autenticada (isolamento estrito de domínio).
- **FR-011**: A consulta DEVE retornar exclusivamente estruturas de dados dedicadas desacopladas das entidades internas de persistência, com tratamento global padronizado de erros que não exponha detalhes internos nem produza falhas inesperadas do servidor.
- **FR-012**: A organização modular existente entre os cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro) DEVE ser integralmente preservada, concentrando todos os artefatos desta funcionalidade dentro do domínio de Clientes.
- **FR-013**: A entrega DEVE incluir cobertura automatizada espelhando a estrutura do domínio de Clientes (cobrindo visão do dia, visão da semana, viradas de mês e de ano, desconsideração do ano de nascimento, clientes sem data de nascimento, clientes inativas, ordenação cronológica, lista vazia, validação de período inválido, bloqueio sem credencial válida e isolamento estrito entre cabeleireiras) e atualização da coleção versionada de verificação manual do projeto com os cenários de visão do dia, visão da semana e período inválido, reutilizando as variáveis de ambiente existentes sem credenciais fixas.

### Key Entities

- **Aniversariante do Período** (visão somente-leitura): Representa uma cliente ativa elegível para parabenização no painel inicial dentro do período consultado, reunindo identificador, nome, telefone íntegro, data de nascimento, referência de dia/mês do aniversário e indicador de aniversário na data atual.
- **Cliente** (domínio de Clientes): Pessoa atendida no salão, vinculada obrigatoriamente a uma cabeleireira proprietária, contendo identificador, nome, telefone, data de nascimento opcional e indicador de cadastro ativo.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada que estabelece a fronteira estrita de isolamento de todas as consultas de aniversariantes.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das clientes ativas com data de nascimento correspondente à data atual ou à janela móvel de 7 dias são retornadas corretamente (desconsiderando o ano de nascimento e tratando 100% das viradas de mês e de ano na ordem cronológica correta).
- **SC-002**: 0 erros causados por clientes sem data de nascimento preenchida ou nascidas em 29 de fevereiro, e 0% de falsos positivos vindos de clientes inativadas ou de datas fora da janela solicitada.
- **SC-003**: 100% das solicitações com período inválido ou em branco recebem erro claro de validação e 100% dos períodos sem aniversariantes retornam sucesso com lista vazia, com 0 falhas internas inesperadas.
- **SC-004**: Em cenários automatizados com múltiplas profissionais independentes, 100% das consultas retornam exclusivamente clientes da profissional autenticada (0 vazamentos entre contas) e 100% das solicitações sem credencial válida são bloqueadas.
- **SC-005**: 100% das consultas concluem em menos de 1 segundo em condições normais de operação para uma carteira típica de salão (até 1.000 clientes por profissional), permitindo ação imediata de contato ao abrir o painel inicial.
- **SC-006**: 100% dos artefatos permanecem concentrados no domínio de Clientes preservando os cinco domínios do sistema, e 100% dos cenários adicionados à coleção versionada de verificação manual operam com sucesso sem credenciais fixas.

## Assumptions

- Esta especificação evolui diretamente os recursos entregues em `001-entidades-dominio`, no card `[S2-01]` (autenticação e isolamento de domínio) e em `003-crud-clientes-isolamento`, reutilizando o campo de data de nascimento já existente na entidade de Cliente e o mecanismo centralizado de autenticação e resolução da cabeleireira proprietária.
- A visão semanal (`SEMANA`) adota a janela móvel de 7 dias corridos iniciada na data atual (`hoje` até `hoje + 6 dias`, inclusive), oferecendo previsibilidade constante em qualquer dia da semana e tratamento uniforme em viradas de mês e de ano.
- Quando o filtro de período for omitido na consulta, assume-se a visão diária (`DIA`) como comportamento padrão.
- A data de referência ("hoje") utiliza a data calendário corrente do ambiente de execução no fuso horário padrão da aplicação.
- A comparação estrita por dia e mês implica que aniversariantes de 29 de fevereiro sejam listadas em 29 de fevereiro de anos bissextos e ignoradas com segurança (sem erros) em anos não bissextos.
- Clientes inativadas logicamente são excluídas dos alertas proativos de aniversário no painel inicial, em consonância com o padrão adotado em `003-crud-clientes-isolamento` e `010-retornos-pendentes-recorrencia`.
- A definição exata de rotas, nomenclatura de parâmetros e campos de saída, estratégia de consulta e estrutura dos cenários da coleção de verificação manual será detalhada na fase de planejamento técnico (`/speckit.plan`).
