# Feature Specification: Gestão Completa de Clientes com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-14  
**Status**: Draft  
**Input**: User description: "Implementar o card [S2-02] — CRUD completo de Clientes com isolamento de domínio por cabeleireira no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Cadastro de Nova Cliente no Domínio da Cabeleireira (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero cadastrar novas clientes informando nome, telefone e, opcionalmente, data de nascimento e observações gerais, para manter minha carteira organizada e automaticamente vinculada apenas à minha conta profissional.

**Why this priority**: O cadastro de clientes é o ponto de partida operacional do relacionamento com a clientela e pré-requisito direto para registrar agendamentos, histórico técnico e contatos rápidos.

**Independent Test**: Pode ser testada de forma independente enviando solicitações autenticadas de cadastro com dados completos e com dados mínimos obrigatórios, verificando a persistência vinculada exclusivamente à profissional autenticada, o retorno da representação cadastral criada e a rejeição padronizada de dados inválidos.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada informando nome, telefone, data de nascimento válida e observações gerais, **When** a profissional solicita o cadastro da cliente, **Then** o sistema cria o registro vinculado exclusivamente à cabeleireira autenticada e retorna todos os dados cadastrais estruturados da cliente criada (incluindo seu identificador único).
2. **Given** uma cabeleireira autenticada informando apenas os campos obrigatórios (nome e telefone) e omitindo data de nascimento e observações gerais, **When** a profissional solicita o cadastro da cliente, **Then** o sistema cria o registro normalmente mantendo os campos opcionais ausentes sem erro.
3. **Given** uma solicitação de cadastro com nome ou telefone ausentes, em branco ou acima do limite permitido, ou com data de nascimento inválida ou futura, **When** o sistema valida os dados de entrada, **Then** o cadastro é rejeitado com mensagens de erro de validação claras e padronizadas, sem criar o registro e sem gerar falha interna inesperada.
4. **Given** uma cabeleireira autenticada enviando, intencionalmente ou por engano, o identificador de outra profissional nos dados de entrada ou parâmetros ao cadastrar uma cliente, **When** o cadastro é processado, **Then** o sistema ignora qualquer referência externa de propriedade e vincula a nova cliente exclusivamente à cabeleireira extraída da credencial autenticada.

---

### User Story 2 - Listagem e Busca Rápida de Clientes Próprias (Priority: P1)

Como cabeleireira, quero listar minhas clientes ativas e filtrá-las opcionalmente por trecho do nome ou do telefone (sem distinção entre maiúsculas e minúsculas), para localizar e selecionar rapidamente a cliente desejada durante o atendimento e o agendamento.

**Why this priority**: A localização instantânea de clientes próprias é indispensável na rotina corrida do salão, especialmente na tela de agenda para evitar duplicidade de cadastro e agilizar o agendamento.

**Independent Test**: Pode ser testada de forma independente consultando a listagem sem filtros e com filtros parciais por nome e por telefone em diferentes variações de caixa, confirmando a ordenação previsível, a restrição estrita às clientes ativas da profissional autenticada e o retorno de lista vazia quando não houver correspondências.

**Acceptance Scenarios**:

1. **Given** múltiplas clientes ativas e inativas cadastradas para a cabeleireira autenticada e outras clientes pertencentes a outra profissional, **When** a cabeleireira solicita a listagem geral sem filtro de busca, **Then** o sistema retorna todas e apenas as suas próprias clientes ativas, ordenadas alfabeticamente pelo nome.
2. **Given** clientes ativas cadastradas para a cabeleireira autenticada, **When** a profissional aplica um filtro parcial por nome misturando letras maiúsculas e minúsculas ou espaços externos, **Then** o sistema retorna apenas as suas clientes ativas cujo nome contenha o termo informado, ignorando diferenças de caixa e espaços extras nas extremidades.
3. **Given** clientes ativas cadastradas com diferentes telefones, **When** a profissional aplica um filtro parcial por dígitos do telefone, **Then** o sistema retorna apenas as suas clientes ativas cujo telefone corresponda ao trecho informado.
4. **Given** uma cabeleireira sem clientes cadastradas ou com um termo de busca sem correspondências, **When** a listagem é solicitada, **Then** o sistema retorna uma lista vazia sem erros.

---

### User Story 3 - Consulta Detalhada e Atualização de Dados Cadastrais (Priority: P1)

Como cabeleireira, quero visualizar todos os dados de uma cliente específica da minha carteira e atualizar suas informações cadastrais (nome, telefone, data de nascimento e observações gerais), para manter contatos e preferências sempre corretos e atualizados.

**Why this priority**: Dados de contato ou anotações cadastrais mudam com frequência; a consulta detalhada e a atualização segura garantem confiabilidade contínua das informações de relacionamento com as clientes sem recriar registros.

**Independent Test**: Pode ser testada de forma independente consultando os detalhes de uma cliente própria ativa pelo identificador e submetendo atualizações válidas (incluindo preenchimento ou limpeza de campos opcionais) e inválidas, verificando a integridade dos dados persistidos e a manutenção da propriedade original.

**Acceptance Scenarios**:

1. **Given** uma cliente ativa pertencente à cabeleireira autenticada, **When** a profissional consulta os detalhes da cliente pelo seu identificador, **Then** o sistema retorna a representação cadastral completa da cliente (identificador, nome, telefone, data de nascimento e observações gerais), sem expor entidades internas de persistência nem dados sensíveis da conta.
2. **Given** uma cliente ativa pertencente à cabeleireira autenticada, **When** a profissional envia uma atualização válida alterando nome, telefone, data de nascimento e/ou observações gerais (inclusive preenchendo ou limpando os campos opcionais), **Then** o sistema persiste as alterações preservando a vinculação à mesma profissional e retorna os dados atualizados.
3. **Given** uma tentativa de atualizar uma cliente própria informando nome ou telefone em branco, excedendo o tamanho máximo ou informando data de nascimento futura ou inválida, **When** o sistema valida a solicitação, **Then** a atualização é rejeitada com mensagens de validação padronizadas e os dados anteriores da cliente permanecem intactos.

---

### User Story 4 - Inativação Segura de Cliente Preservando Histórico (Priority: P2)

Como cabeleireira, quero remover da minha lista ativa uma cliente que não frequenta mais o salão ou que foi cadastrada por engano, com a garantia de que eventuais atendimentos e fichas técnicas anteriores não sejam perdidos nem corrompam os registros financeiros.

**Why this priority**: Embora menos frequente que o cadastro e a consulta diária, a remoção/inativação segura completa o ciclo de vida cadastral e protege a integridade histórica dos atendimentos já realizados.

**Independent Test**: Pode ser testada de forma independente inativando uma cliente própria sem atendimentos e outra com histórico de atendimentos vinculados, confirmando que ambas deixam de aparecer nas operações ativas enquanto todos os registros históricos de atendimento e valores financeiros permanecem intactos.

**Acceptance Scenarios**:

1. **Given** uma cliente ativa pertencente à cabeleireira autenticada, **When** a profissional solicita a remoção/inativação dessa cliente pelo identificador, **Then** a cliente é inativada logicamente com sucesso e deixa de aparecer em listagens e buscas ativas subsequentes.
2. **Given** uma cliente ativa pertencente à cabeleireira autenticada que já possui atendimentos e fichas técnicas vinculadas, **When** a profissional solicita sua remoção/inativação, **Then** a operação é concluída sem erro e todo o histórico de atendimentos e valores financeiros vinculados permanece preservado integralmente.
3. **Given** uma cliente já inativada anteriormente, **When** a cabeleireira tenta consultar seus detalhes, atualizar seus dados ou inativá-la novamente pelo identificador, **Then** o sistema trata o registro como inexistente ou indisponível no escopo ativo da conta autenticada.

---

### User Story 5 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras (Priority: P1)

Como cabeleireira e gestora dos dados das minhas clientes, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam operar sobre clientes e de que nenhuma outra profissional consiga visualizar, buscar, editar ou inativar minhas clientes, nem descobrir se determinado identificador pertence à minha carteira.

**Why this priority**: O isolamento estrito de domínio entre cabeleireiras e a exigência de credencial válida em todas as operações são regras invioláveis de segurança e privacidade do produto.

**Independent Test**: Pode ser testada de forma independente executando todas as operações sem credencial ou com credencial inválida/expirada, e simulando duas profissionais distintas (Profissional A e Profissional B) tentando acessar, buscar, atualizar e inativar registros uma da outra.

**Acceptance Scenarios**:

1. **Given** qualquer operação de criação, listagem, busca, detalhamento, atualização ou inativação de cliente, **When** uma solicitação é enviada sem credencial de acesso, com formato inválido, com assinatura adulterada ou com prazo expirado, **Then** o sistema bloqueia a operação imediatamente como não autorizada antes de processar qualquer regra de negócio.
2. **Given** clientes cadastradas para a Profissional A e clientes cadastradas para a Profissional B (inclusive com nomes ou telefones semelhantes), **When** a Profissional A realiza listagens ou buscas, **Then** apenas as clientes da Profissional A são consideradas e exibidas, sem qualquer vazamento de registros da Profissional B.
3. **Given** uma cliente pertencente à Profissional B ou um identificador inexistente, **When** a Profissional A tenta detalhar, atualizar ou inativar esse identificador, **Then** a operação é bloqueada com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais), e os dados da Profissional B permanecem completamente intactos.

---

### Edge Cases

- **Campos obrigatórios ausentes, nulos ou apenas espaços em branco**: tentativas de criar ou atualizar uma cliente sem `nome` ou `telefone`, ou contendo apenas espaços, devem ser rejeitadas na validação de entrada com mensagens claras e padronizadas.
- **Excesso de tamanho nos campos de texto**: valores de `nome` acima de 150 caracteres ou de `telefone` acima de 20 caracteres devem ser rejeitados de forma controlada pela validação.
- **Data de nascimento inválida ou futura**: datas malformadas ou posteriores à data atual devem ser rejeitadas com resposta clara de erro de validação, sem causar erro interno.
- **Limpeza de campos opcionais na atualização**: omitir ou enviar nulos `data de nascimento` ou `observações gerais` durante uma atualização deve remover ou manter ausentes esses valores opcionais de forma limpa.
- **Filtro de busca vazio, apenas espaços ou sem correspondências**: buscas sem termo ou apenas com espaços em branco devem se comportar como listagem completa das clientes ativas da profissional; buscas sem correspondências devem retornar lista vazia.
- **Tentativa de falsificação de proprietária**: qualquer identificador de cabeleireira enviado no corpo ou em parâmetros da solicitação deve ser ignorado, prevalecendo sempre a identidade extraída da credencial autenticada.
- **Acesso cruzado ou identificador inexistente**: solicitações de detalhamento, atualização ou inativação para um identificador inexistente, inativo ou pertencente a outra cabeleireira devem produzir comportamento uniforme de recurso indisponível/inexistente no escopo da conta.
- **Re-inativação ou edição de cliente já inativada**: operações direcionadas a uma cliente já inativada não devem alterar registros históricos nem expor a cliente como ativa.
- **Nomes ou telefones idênticos em contas diferentes ou na mesma conta**: duas cabeleireiras distintas podem cadastrar clientes com o mesmo nome ou telefone de forma totalmente independente; dentro da mesma conta, nomes ou telefones compartilhados (por exemplo, familiares ou homônimas) não devem gerar conflito inesperado.
- **Corpo de solicitação malformado**: cargas inválidas ou ilegíveis devem ser tratadas de maneira padronizada como erro de entrada do cliente, sem vazar detalhes internos do servidor.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE permitir que uma cabeleireira autenticada cadastre uma nova cliente informando os campos obrigatórios (`nome` e `telefone`) e os campos opcionais (`data de nascimento` e `observações gerais`), retornando os dados cadastrais estruturados da cliente criada com seu identificador único.
- **FR-002**: O sistema DEVE vincular automaticamente toda nova cliente exclusivamente à cabeleireira autenticada obtida a partir do contexto único de identidade do domínio de Acesso/Conta, ignorando qualquer identificador de profissional eventualmente enviado nos dados ou parâmetros da solicitação.
- **FR-003**: O sistema DEVE validar os dados de entrada na criação e na atualização de clientes, exigindo `nome` não vazio (até 150 caracteres), `telefone` não vazio (até 20 caracteres, preservado em formato adequado para higienização posterior em atalhos de contato), `data de nascimento` opcional (quando informada, data de calendário válida sem horário e não futura) e `observações gerais` opcionais em texto livre, rejeitando entradas inválidas com mensagens claras e padronizadas.
- **FR-004**: O sistema DEVE permitir que a cabeleireira autenticada liste exclusivamente suas próprias clientes ativas em ordenação previsível (ordem alfabética pelo nome).
- **FR-005**: O sistema DEVE oferecer filtro de busca opcional na listagem por correspondência parcial em `nome` e/ou `telefone` (sem distinção entre maiúsculas e minúsculas e desconsiderando espaços externos), restrito estritamente às clientes ativas da cabeleireira autenticada e retornando lista vazia quando não houver correspondências.
- **FR-006**: O sistema DEVE permitir que a cabeleireira autenticada consulte os dados cadastrais completos de uma cliente ativa específica pelo identificador, exclusivamente quando essa cliente pertencer ao seu domínio.
- **FR-007**: O sistema DEVE permitir que a cabeleireira autenticada atualize os dados cadastrais (`nome`, `telefone`, `data de nascimento` e `observações gerais`) de uma cliente ativa pertencente ao seu domínio, preservando a propriedade original da conta.
- **FR-008**: O sistema DEVE permitir que a cabeleireira autenticada remova/inative uma cliente ativa pertencente ao seu domínio por meio de inativação lógica, excluindo-a das listagens, buscas e operações ativas subsequentes enquanto preserva integralmente quaisquer atendimentos, fichas técnicas e valores financeiros históricos vinculados a ela.
- **FR-009**: O sistema DEVE exigir credencial autenticada válida em todas as operações do módulo de clientes, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio.
- **FR-010**: O sistema DEVE aplicar isolamento estrito de domínio em todas as consultas, buscas, criações, atualizações e inativações de clientes, filtrando explicitamente todas as operações de leitura e escrita pela identificação da cabeleireira proprietária.
- **FR-011**: O sistema DEVE bloquear tentativas de detalhar, atualizar ou inativar um identificador pertencente a outra cabeleireira, um identificador inexistente ou uma cliente já inativada com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais, em consonância com o padrão definido no card anterior), mantendo os registros de outras profissionais inalterados.
- **FR-012**: O sistema DEVE utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência em todas as operações de clientes, sem nunca expor diretamente entidades de persistência ou dados internos da conta.
- **FR-013**: O sistema DEVE tratar de forma global e padronizada todos os fluxos de erro previstos (falhas de validação, credenciais ausentes ou inválidas, carga malformada e recursos não encontrados/indisponíveis), sem expor rastreamentos internos e sem produzir falhas internas inesperadas do servidor.
- **FR-014**: O módulo de clientes DEVE reutilizar diretamente os mecanismos de resolução da cabeleireira autenticada e de verificação de propriedade fornecidos pelo domínio de Acesso/Conta, sem duplicar lógica de leitura ou validação de credenciais.
- **FR-015**: A entrega DEVE preservar integralmente a organização modular existente do servidor nos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), mantendo todos os artefatos de gerenciamento de clientes encapsulados dentro do domínio de Clientes.

### Key Entities

- **Cliente** (domínio de Clientes): Representa uma cliente atendida no salão sob responsabilidade exclusiva de uma cabeleireira. Atributos essenciais: identificador único, referência obrigatória à `Usuária` proprietária, `nome` (obrigatório, até 150 caracteres), `telefone` (obrigatório, até 20 caracteres, pronto para uso em atalhos rápidos de contato), `data de nascimento` (opcional, data de calendário sem componente horário), `observações gerais` (opcional, texto livre) e estado de atividade (indica se a cliente está ativa ou inativada logicamente).
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada resolvida exclusivamente a partir do contexto de segurança da solicitação, definindo a fronteira estrita de propriedade das clientes.
- **Histórico de Atendimentos Vinculado** (domínio de Agenda, referência de integridade): Conjunto de atendimentos e fichas técnicas associados à cliente, que deve ser preservado intacto quando a cliente sofre inativação lógica.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos fluxos de criação, listagem, busca, detalhamento, atualização e inativação de clientes funcionam de ponta a ponta para uma cabeleireira autenticada operando exclusivamente sobre suas próprias clientes ativas.
- **SC-002**: 100% das solicitações com dados inválidos (campos obrigatórios ausentes ou em branco, limites de tamanho excedidos, datas de nascimento inválidas ou futuras, carga malformada) recebem respostas claras e padronizadas de erro de validação, com 0 falhas internas inesperadas do servidor.
- **SC-003**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das tentativas de acesso cruzado (listagem, busca, detalhamento, atualização e inativação de clientes de outra profissional) são bloqueadas com 0 vazamentos de dados, 0 indícios de existência de registros alheios e 0 alterações indevidas em dados de terceiros.
- **SC-004**: 100% das buscas parciais por nome ou telefone (com diferentes combinações de maiúsculas e minúsculas) retornam exatamente o subconjunto correspondente de clientes ativas da profissional autenticada em menos de 1 segundo para uma carteira típica de salão (até 1.000 clientes por profissional).
- **SC-005**: 100% das operações de clientes enviadas sem credencial válida são bloqueadas antes de alcançar qualquer regra de negócio.
- **SC-006**: 100% das inativações de clientes que possuem atendimentos históricos vinculados preservam integralmente todos os atendimentos e registros financeiros associados enquanto removem a cliente da carteira ativa, mantendo 100% de aderência à separação modular dos cinco domínios do sistema.

## Assumptions

- Esta especificação apoia-se integralmente na modelagem de domínio entregue em `001-entidades-dominio` e no mecanismo de autenticação sem estado, resolução da profissional autenticada e política anti-enumeração entregues em `002-autenticacao-jwt-isolamento` (`[S2-01]`).
- Adota-se a inativação lógica (desativação do cadastro sem exclusão física) como estratégia uniforme para remoção de clientes, garantindo que a cabeleireira consiga remover clientes da carteira ativa mesmo quando já existam atendimentos vinculados, sem comprometer a integridade histórica das fichas técnicas nem da apuração financeira 60/40. Fluxos de reativação ou consulta a clientes inativas ficam fora do escopo deste card.
- Em consistência com o padrão estabelecido no card `[S2-01]`, qualquer tentativa de detalhar, atualizar ou inativar uma cliente pertencente a outra cabeleireira, inexistente ou já inativada recebe tratamento uniforme de recurso indisponível ou inexistente no escopo da conta autenticada, evitando enumeração de identificadores entre profissionais.
- Os números de telefone são armazenados preservando o valor informado pela profissional (com remoção de espaços externos) dentro do limite de tamanho definido; a higienização para construção de atalhos de contato e as consultas específicas de aniversariantes e retornos pendentes pertencem a cards posteriores previstos na constituição do projeto.
- A listagem padrão retorna todas as clientes ativas da cabeleireira autenticada ordenadas alfabeticamente pelo nome (sem distinção entre maiúsculas e minúsculas), volume adequado para a operação diária de um salão no MVP sem exigir paginação complexa nesta entrega.
- Clientes homônimas ou com o mesmo telefone de contato são permitidas entre contas de cabeleireiras distintas (independência total entre domínios) e também não são bloqueadas dentro da carteira de uma mesma cabeleireira (por exemplo, familiares que compartilham telefone).
