# Feature Specification: Criação e Listagem de Atendimentos na Agenda com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-21  
**Status**: Draft  
**Input**: User description: "Implementar o card [S3-01] — Criação e Listagem de Atendimentos (Agenda) com isolamento de domínio por cabeleireira no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Agendamento de Novo Atendimento com Cliente e Serviços Próprios (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero agendar um novo atendimento informando a cliente, a data e hora do horário marcado e a lista de serviços desejados, para organizar minha agenda diária e semanal com vínculo automático e exclusivo à minha conta profissional.

**Why this priority**: O registro de agendamentos é o fluxo central do domínio de Agenda e pré-requisito direto para o controle de execução de serviços, precificação praticada, transições de situação e histórico da ficha técnica.

**Independent Test**: Pode ser testada de forma independente enviando solicitações autenticadas de agendamento com uma cliente ativa própria, data e hora válidas e um ou múltiplos serviços ativos do catálogo próprio, verificando a persistência atômica do atendimento e de seus itens com situação inicial `AGENDADO`, o cálculo inicial dos valores a partir do catálogo e a rejeição padronizada de entradas inválidas ou referências indisponíveis.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada informando uma cliente ativa própria, uma data e hora válidas e uma lista não vazia com um ou múltiplos serviços ativos do próprio catálogo, **When** a profissional solicita a criação do atendimento, **Then** o sistema persiste atomicamente o atendimento e todos os seus itens vinculados à conta autenticada com situação obrigatoriamente igual a `AGENDADO`, copia o preço padrão vigente de cada serviço como preço praticado inicial do item, apura o valor total como a soma exata desses itens e retorna a representação estruturada completa do atendimento criado (identificador, data e hora, situação, valor total, dados resumidos da cliente — identificador, nome e telefone — e lista de itens/serviços vinculados com categoria, nome/variação e preço praticado).
2. **Given** uma cabeleireira autenticada enviando, intencionalmente ou por engano, uma situação inicial diferente de `AGENDADO` ou o identificador de outra profissional nos dados ou parâmetros ao agendar um atendimento, **When** a criação é processada, **Then** o sistema ignora ou recusa qualquer tentativa de manipulação de propriedade ou de situação inicial, vincula o atendimento exclusivamente à cabeleireira extraída da credencial autenticada e grava o registro obrigatoriamente com situação `AGENDADO`.
3. **Given** uma solicitação de agendamento com cliente ausente, data e hora ausentes ou em formato inválido, lista de serviços ausente ou vazia, ou item contendo referência nula de serviço, **When** o sistema valida os dados de entrada, **Then** a criação é rejeitada com mensagens de validação claras e padronizadas, sem gravar atendimento nem itens e sem gerar falha interna inesperada.
4. **Given** uma solicitação de agendamento referenciando cliente inexistente, inativada logicamente ou pertencente a outra cabeleireira, ou contendo qualquer serviço inexistente, inativado logicamente ou pertencente ao catálogo de outra profissional (mesmo que acompanhado por serviços válidos próprios), **When** o sistema verifica a existência e a propriedade dos vínculos, **Then** toda a operação é recusada atomicamente com resposta uniforme de recurso inexistente ou indisponível no escopo ativo da conta autenticada, sem persistência parcial.

---

### User Story 2 - Listagem Cronológica da Agenda por Data ou Período (Priority: P1)

Como cabeleireira, quero listar meus atendimentos ordenados cronologicamente por data e hora, podendo filtrar por uma data específica (visão diária) ou por um intervalo de datas e horários (visão semanal ou por período), para acompanhar rapidamente os horários marcados no salão.

**Why this priority**: A visualização diária e semanal dos atendimentos é a consulta mais frequente na rotina do salão para planejar encaixes, confirmar horários e conferir clientes e serviços previstos.

**Independent Test**: Pode ser testada de forma independente consultando a agenda sem filtros, filtrando por uma data específica (validando a cobertura do dia inteiro), filtrando por intervalo de início e fim (validando limites inclusivos) e enviando filtros inconsistentes ou malformados, confirmando a ordenação cronológica crescente, a presença dos dados resumidos da cliente e dos itens vinculados e a restrição exclusiva à profissional autenticada.

**Acceptance Scenarios**:

1. **Given** atendimentos cadastrados em diferentes dias e horários para a cabeleireira autenticada e outros atendimentos pertencentes a outra profissional, **When** a cabeleireira solicita a listagem filtrando por uma data específica, **Then** o sistema retorna apenas os atendimentos da cabeleireira autenticada compreendidos ao longo de todo aquele dia de calendário (do primeiro ao último instante do dia), ordenados cronologicamente por data e hora (com desempate determinístico por identificador), contendo em cada registro os dados essenciais do atendimento (`identificador`, `data e hora`, `situação`, `valor total`), os dados resumidos da cliente (`identificador`, `nome`, `telefone`) e a lista de itens/serviços vinculados.
2. **Given** atendimentos cadastrados ao longo de vários dias ou semanas para a cabeleireira autenticada, **When** a profissional informa um intervalo válido com `início` e `fim`, **Then** o sistema retorna exclusivamente os seus atendimentos compreendidos integralmente entre o início e o fim do período (incluindo as extremidades), em ordem cronológica crescente.
3. **Given** uma cabeleireira solicitando a listagem sem filtros ou para uma data ou período sem agendamentos registrados, **When** a consulta é executada, **Then** sem filtros o sistema retorna todos os seus atendimentos em ordem cronológica crescente, e sem correspondências retorna uma lista vazia sem erros.
4. **Given** uma solicitação de listagem com `início` posterior a `fim`, formato temporal inválido, intervalo incompleto (apenas `início` ou apenas `fim`) ou combinação simultânea conflitante de filtro por data específica com filtro por intervalo, **When** o sistema valida os parâmetros de consulta, **Then** a solicitação é rejeitada com mensagem clara e padronizada de erro de validação, sem gerar falha interna inesperada.

---

### User Story 3 - Consulta Detalhada de Atendimento por Identificador (Priority: P2)

Como cabeleireira, quero consultar os detalhes completos de um atendimento específico pelo seu identificador, para conferir individualmente a data e hora marcadas, a situação, o valor total, os dados resumidos da cliente e todos os serviços vinculados.

**Why this priority**: A consulta unitária complementa a listagem da agenda e prepara a navegação direta para conferência, ajuste de valores, transição de situação e registro da ficha técnica em entregas futuras.

**Independent Test**: Pode ser testada de forma independente consultando um atendimento próprio existente (incluindo cenários em que a cliente ou algum serviço vinculado tenha sido inativado após o agendamento) e tentando consultar identificadores inexistentes ou pertencentes a outra profissional.

**Acceptance Scenarios**:

1. **Given** um atendimento existente pertencente à cabeleireira autenticada, **When** a profissional solicita os detalhes desse atendimento pelo identificador, **Then** o sistema retorna a representação estruturada completa do atendimento, incluindo dados resumidos da cliente e todos os itens/serviços vinculados, mesmo que a cliente ou algum serviço vinculado tenha sido inativado logicamente após a criação do atendimento.
2. **Given** um identificador inexistente ou pertencente a outra cabeleireira, **When** a profissional tenta consultar os detalhes desse identificador, **Then** o sistema bloqueia o acesso com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada, sem vazar informações nem confirmar a existência de registros alheios.

---

### User Story 4 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras na Agenda (Priority: P1)

Como cabeleireira e proprietária da minha agenda, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam operar sobre atendimentos e de que nenhuma outra profissional consiga criar atendimentos usando minhas clientes ou meus serviços, nem listar ou consultar meus horários marcados.

**Why this priority**: O isolamento estrito de domínio entre cabeleireiras e a proteção de todas as operações por credencial válida são requisitos invioláveis de segurança e privacidade da plataforma.

**Independent Test**: Pode ser testada de forma independente executando criação, listagem e detalhamento sem credencial ou com credencial inválida/expirada, e simulando duas profissionais distintas (Profissional A e Profissional B) tentando agendar com recursos uma da outra ou visualizar atendimentos alheios.

**Acceptance Scenarios**:

1. **Given** qualquer operação de criação, listagem ou detalhamento de atendimento, **When** uma solicitação é enviada sem credencial de acesso, com formato inválido, com assinatura adulterada ou com prazo expirado, **Then** o sistema bloqueia imediatamente a operação como não autorizada ou proibida antes de executar qualquer regra de negócio.
2. **Given** atendimentos registrados para a Profissional A e para a Profissional B nos mesmos dias e horários, **When** a Profissional A consulta a agenda (geral, por data específica ou por intervalo), **Then** exclusivamente os atendimentos da Profissional A são exibidos, sem qualquer vazamento de dados da Profissional B.
3. **Given** uma cliente ou um serviço pertencentes à Profissional B, ou um atendimento já agendado da Profissional B, **When** a Profissional A tenta criar um atendimento referenciando a cliente ou o serviço alheio (isoladamente ou misturado com itens próprios) ou tenta detalhar o atendimento da Profissional B, **Then** a operação é bloqueada com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada, mantendo todos os dados da Profissional B completamente inalterados.

---

### Edge Cases

- **Campos obrigatórios ausentes ou nulos na criação**: solicitações sem `cliente`, sem `data e hora`, sem lista de serviços, com lista de serviços vazia ou contendo algum item com identificador de serviço nulo devem ser rejeitadas com mensagens padronizadas de validação.
- **Mistura de serviços válidos e inválidos na mesma lista**: se a lista contiver serviços ativos da própria profissional junto com ao menos um serviço inexistente, inativo ou de outra profissional, nenhum registro (nem atendimento, nem itens válidos) pode ser gravado.
- **Clientes ou serviços inativados antes vs. depois do agendamento**: novos agendamentos exigem cliente ativa e serviços ativos pertencentes à profissional autenticada; atendimentos já existentes continuam íntegros e visíveis na listagem e no detalhamento mesmo se a cliente ou algum serviço vinculado for inativado logicamente posteriormente.
- **Tentativa de forçar situação ou proprietária na criação**: qualquer valor de situação diferente de `AGENDADO` ou qualquer identificador de profissional enviado nos dados ou parâmetros da solicitação não deve ser aceito nem utilizado para substituir `AGENDADO` ou a identidade extraída da credencial autenticada.
- **Limites de intervalo e consistência dos filtros de listagem**: `início` igual a `fim` deve ser aceito (cobrindo o dia ou instante informado); `início` posterior a `fim`, intervalo incompleto (somente `início` ou somente `fim`), combinação simultânea de filtro por data específica e filtro por intervalo (`início`/`fim`) ou formatos temporais inválidos devem ser rejeitados com erro padronizado de validação.
- **Atendimentos nas extremidades do dia ou do período**: registros marcados no primeiro instante (`00:00:00`) ou no último instante válido do dia (`23:59:59`) devem ser incluídos corretamente tanto no filtro diário quanto no filtro por faixa de datas.
- **Encaixes, horários simultâneos e lançamentos retroativos**: múltiplos atendimentos no mesmo horário ou em datas passadas devem ser permitidos para acomodar a rotina real do salão (tempo de pausa de química/coloração e registro de atendimentos já realizados), mantendo ordenação cronológica determinística por `data e hora` e identificador.
- **Serviço repetido na mesma solicitação**: quando a lista de serviços contém itens repetidos do próprio catálogo ativo, cada entrada válida deve gerar seu item correspondente ou seguir soma consistente sem causar erro inesperado de persistência ou distorção do valor total.
- **Preservação de preços após reajuste no catálogo**: alterações posteriores no preço padrão de um serviço no catálogo não podem modificar o preço praticado nem o valor total já persistidos em atendimentos criados anteriormente.
- **Carga de entrada malformada ou tipos incompatíveis**: corpos ilegíveis ou valores incompatíveis para identificadores, datas ou horários devem ser tratados de maneira padronizada como erro de entrada, sem expor rastreamentos técnicos internos do servidor.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE permitir que uma cabeleireira autenticada agende um novo atendimento informando a referência obrigatória da cliente, a data e hora obrigatórias do atendimento e a lista obrigatória não vazia de serviços/itens, retornando os dados estruturados completos do atendimento criado com seu identificador único.
- **FR-002**: O sistema DEVE vincular automática e exclusivamente todo novo atendimento à cabeleireira autenticada resolvida a partir do contexto único de identidade do domínio de Acesso/Conta, ignorando qualquer identificador de profissional eventualmente enviado nos dados ou parâmetros da solicitação.
- **FR-003**: O sistema DEVE persistir obrigatoriamente todo atendimento recém-criado com situação inicial `AGENDADO`, ignorando ou não aceitando qualquer tentativa externa de definir situação arbitrária no momento da criação.
- **FR-004**: O sistema DEVE validar que a cliente informada no agendamento exista, esteja ativa na carteira e pertença à cabeleireira autenticada; caso contrário, DEVE recusar a criação com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada.
- **FR-005**: O sistema DEVE validar que a lista de serviços informada no agendamento contenha ao menos um item válido (sem referências nulas) e que todos os serviços referenciados existam, estejam ativos no catálogo e pertençam à cabeleireira autenticada; caso qualquer serviço falhe nessa verificação, DEVE recusar integralmente a operação sem persistência parcial e com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada.
- **FR-006**: O sistema DEVE persistir na mesma unidade atômica de gravação o atendimento e todos os seus itens de serviço vinculados, inicializando em cada item o preço praticado a partir do preço padrão vigente do respectivo serviço no catálogo e calculando o valor total do atendimento como a soma exata dos preços praticados dos itens, mantendo a estrutura preparada para as evoluções de ajuste de preço praticado (`[S3-02]`), transições de situação (`[S3-03]`) e ficha técnica (`[S3-04]`).
- **FR-007**: O sistema DEVE permitir que uma cabeleireira autenticada liste exclusivamente seus próprios atendimentos em ordem cronológica crescente por data e hora (com desempate determinístico por identificador), retornando para cada registro os dados essenciais do atendimento (`identificador`, `data e hora`, `situação`, `valor total`), dados resumidos da cliente (`identificador`, `nome`, `telefone`) e lista de itens/serviços vinculados.
- **FR-008**: O sistema DEVE suportar na listagem filtro opcional por data específica (cobrindo integralmente o dia inteiro, do início ao fim da data informada, para visão diária da agenda) e filtro opcional por intervalo de período com `início` e `fim` (cobrindo integralmente a faixa informada para visão semanal ou por período), retornando lista vazia quando não houver atendimentos no recorte.
- **FR-009**: O sistema DEVE validar o formato e a consistência dos parâmetros de filtro da listagem, rejeitando com mensagens claras e padronizadas de erro de validação formatos temporais inválidos, intervalos em que `início` seja posterior a `fim`, intervalos incompletos (apenas uma das extremidades informada) ou uso simultâneo conflitante de filtro por data específica e filtro por intervalo.
- **FR-010**: O sistema DEVE permitir que uma cabeleireira autenticada consulte os detalhes completos de um atendimento específico pelo identificador (incluindo dados resumidos da cliente e itens/serviços vinculados) exclusivamente quando o registro pertencer à sua conta, preservando a leitura mesmo se a cliente ou algum serviço vinculado tiver sido inativado logicamente após o agendamento.
- **FR-011**: O sistema DEVE exigir credencial autenticada válida em todas as operações do domínio de Agenda, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio.
- **FR-012**: O sistema DEVE aplicar isolamento estrito de domínio em todas as gravações e consultas de atendimentos, filtrando explicitamente toda busca no armazenamento pela identificação da cabeleireira proprietária e respondendo de forma uniforme (anti-enumeração) para identificadores inexistentes, indisponíveis ou pertencentes a outras profissionais, em consonância com `[S2-01]`, `[S2-02]` e `[S2-03]`.
- **FR-013**: O sistema DEVE utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência em todas as operações da Agenda, nunca expondo diretamente entidades internas (`Atendimento`, `Item de Atendimento`, `Cliente`, `Serviço`, `Usuária`).
- **FR-014**: O sistema DEVE tratar de forma global e padronizada todos os fluxos de erro previstos (falhas de validação de entrada e de filtros, carga malformada, credenciais ausentes ou inválidas e recursos inexistentes ou indisponíveis), sem expor rastreamentos internos e sem produzir falhas internas inesperadas do servidor.
- **FR-015**: O domínio de Agenda DEVE reutilizar diretamente o mecanismo centralizado de resolução da cabeleireira autenticada do domínio de Acesso/Conta e os contratos e consultas de propriedade dos domínios de Clientes e Catálogo, sem duplicar lógica de credenciais ou de validação de propriedade.
- **FR-016**: A entrega DEVE preservar integralmente a arquitetura modular existente do servidor nos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), mantendo todos os artefatos de agendamento e listagem (e seus respectivos testes automatizados espelhados) encapsulados dentro do domínio de Agenda.

### Key Entities

- **Atendimento** (domínio de Agenda): Representa um horário agendado ou atendimento realizado sob responsabilidade exclusiva de uma cabeleireira. Atributos essenciais: identificador único, referência obrigatória à `Usuária` proprietária e à `Cliente`, `data e hora` do atendimento, `situação` (iniciada obrigatoriamente como `AGENDADO`), `valor total` (valor monetário exato não negativo com precisão de centavos, refletindo a soma dos itens), `anotações técnicas` (reservadas para ficha técnica) e coleção de `Itens de Atendimento`.
- **Item de Atendimento** (domínio de Agenda): Representa o vínculo entre um `Atendimento` e um `Serviço do Catálogo`, preservando o `preço praticado` na ocasião (valor monetário exato não negativo com precisão de centavos).
- **Cliente** (domínio de Clientes, referência validada): Registro da carteira da profissional exigido como ativo e próprio no momento do agendamento; fornece `identificador`, `nome` e `telefone` para as representações resumidas exibidas na agenda.
- **Serviço do Catálogo** (domínio de Catálogo, referência validada): Registro do catálogo da profissional exigido como ativo e próprio no momento do agendamento; fornece `categoria`, `nome/variação` e `preço padrão` inicial para composição do item de atendimento.
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada resolvida exclusivamente a partir do contexto de segurança da solicitação, definindo a fronteira estrita de isolamento dos atendimentos e das referências vinculadas.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos agendamentos válidos criados por uma cabeleireira autenticada são persistidos atomicamente com seus itens vinculados, situação inicial igual a `AGENDADO`, preço praticado inicial fiel ao catálogo vigente e valor total correspondente à soma exata dos itens.
- **SC-002**: 100% das listagens de agenda (geral, por data específica ou por intervalo de período) retornam exatamente os atendimentos pertencentes à profissional autenticada no recorte solicitado, em ordem cronológica crescente com dados resumidos da cliente e itens vinculados, em menos de 1 segundo para um histórico típico de salão (até 5.000 atendimentos por profissional).
- **SC-003**: 100% das solicitações com dados inválidos (campos obrigatórios ausentes, lista de serviços vazia ou com item nulo, formatos temporais inválidos, intervalo invertido ou incompleto, filtros conflitantes ou carga malformada) recebem respostas claras e padronizadas de erro de validação, com 0 falhas internas inesperadas do servidor.
- **SC-004**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das tentativas de agendamento cruzado (com cliente ou serviços alheios, mesmo combinados com serviços próprios) e de leitura cruzada (listagem ou detalhamento de atendimentos alheios) são bloqueadas com 0 vazamentos de dados, 0 gravações parciais e 0 alterações indevidas em registros de terceiros.
- **SC-005**: 100% das operações de criação, listagem e detalhamento de atendimentos enviadas sem credencial válida são bloqueadas antes de alcançar qualquer regra de negócio.
- **SC-006**: 100% dos atendimentos já criados permanecem integralmente visíveis na agenda com seus valores praticados preservados mesmo após reajuste de preço ou inativação lógica posterior da cliente ou de serviços vinculados, mantendo 100% de aderência à separação modular dos cinco domínios do sistema.

## Assumptions

- Esta especificação apoia-se integralmente na modelagem de domínio entregue em `001-entidades-dominio`, no mecanismo de autenticação sem estado, resolução da profissional autenticada e política anti-enumeração entregues em `002-autenticacao-jwt-isolamento` (`[S2-01]`) e nos padrões de ciclo de vida, inativação lógica e isolamento consolidados em `003-crud-clientes-isolamento` (`[S2-02]`) e `004-crud-catalogo-servicos` (`[S2-03]`).
- Novos agendamentos exigem cliente ativa e serviços ativos pertencentes à cabeleireira autenticada; tentativas envolvendo registros inativados, inexistentes ou de outra profissional são tratadas de forma uniforme como recurso inexistente ou indisponível no escopo ativo da conta autenticada (evitando enumeração). Por outro lado, atendimentos já persistidos permanecem consultáveis na listagem e no detalhamento mesmo que a cliente ou algum serviço seja inativado logicamente depois.
- Para manter a integridade imediata do registro criado neste card `[S3-01]`, cada item de atendimento criado recebe inicialmente o preço padrão vigente do serviço no catálogo como `preço praticado`, e o `valor total` do atendimento é inicializado com a soma exata dos itens. As regras dedicadas de ajuste ou sobrescrita manual de `preço praticado` e recálculo pertencem ao card `[S3-02]`, as transições de situação (`CONCLUIDO`/`CANCELADO`) pertencem ao card `[S3-03]` e o registro/histórico de `anotações técnicas` da ficha técnica pertence ao card `[S3-04]`.
- O agendamento aceita datas e horários válidos inclusive no passado (para registro de encaixes ou atendimentos já realizados no dia/semana) e permite múltiplos atendimentos no mesmo horário (prática comum em salões durante tempo de pausa de procedimentos químicos ou colorações).
- A listagem retorna a coleção completa de atendimentos da cabeleireira autenticada dentro do recorte temporal selecionado, ordenada cronologicamente por data e hora (com desempate determinístico por identificador), sem paginação complexa nesta entrega de MVP.
- Os filtros por data específica (visão diária) e por intervalo `início`/`fim` (visão semanal ou por faixa) são mutuamente exclusivos na mesma consulta e retornam lista vazia quando não houver correspondências; ambos operam sobre limites inclusivos cobrindo o dia inteiro ou a faixa completa informada.
