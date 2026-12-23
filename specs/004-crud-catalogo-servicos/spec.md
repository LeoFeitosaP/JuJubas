# Feature Specification: Gestão Completa do Catálogo de Serviços com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-15  
**Status**: Draft  
**Input**: User description: "Implementar o card [S2-03] — CRUD completo do Catálogo de Serviços com isolamento de domínio por cabeleireira no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Cadastro de Novo Serviço no Catálogo da Cabeleireira (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero cadastrar serviços no meu catálogo informando categoria, nome/variação, preço padrão e, opcionalmente, o intervalo de dias de recorrência, para estruturar minha tabela de serviços com vínculo automático e exclusivo à minha conta profissional.

**Why this priority**: O catálogo estruturado de serviços é a base operacional para a padronização de preços e para o registro ágil de itens nos atendimentos da agenda.

**Independent Test**: Pode ser testada de forma independente enviando solicitações autenticadas de cadastro com dados completos e com dados mínimos obrigatórios, verificando o vínculo exclusivo à profissional autenticada, o retorno estruturado do serviço criado e a rejeição padronizada de dados inválidos.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada informando categoria (por exemplo, *Corte*, *Coloração* ou *Mechas*), nome/variação (por exemplo, *Simples*, *Com Tratamento*, *Retoque de Raiz* ou *Cabelo Todo*), preço padrão exato não negativo e dias de recorrência positivo (por exemplo, `120` ou `180`), **When** a profissional solicita o cadastro do serviço, **Then** o sistema cria o registro vinculado exclusivamente à cabeleireira autenticada e retorna todos os dados estruturados do serviço criado (incluindo seu identificador único).
2. **Given** uma cabeleireira autenticada informando apenas os campos obrigatórios (categoria, nome/variação e preço padrão igual ou superior a zero) e omitindo os dias de recorrência, **When** a profissional solicita o cadastro do serviço, **Then** o sistema cria o registro normalmente mantendo o campo de recorrência ausente sem erro.
3. **Given** uma solicitação de cadastro com categoria ou nome/variação ausentes, em branco ou acima do limite permitido, preço padrão ausente, negativo ou com precisão decimal inválida, ou dias de recorrência menor ou igual a zero, **When** o sistema valida os dados de entrada, **Then** o cadastro é rejeitado com mensagens de erro de validação claras e padronizadas, sem criar o registro e sem gerar falha interna inesperada.
4. **Given** uma cabeleireira autenticada enviando, intencionalmente ou por engano, o identificador de outra profissional nos dados de entrada ou parâmetros ao cadastrar um serviço, **When** o cadastro é processado, **Then** o sistema ignora qualquer referência externa de propriedade e vincula o novo serviço exclusivamente à cabeleireira extraída da credencial autenticada.

---

### User Story 2 - Listagem, Filtro por Categoria e Busca Rápida no Catálogo Próprio (Priority: P1)

Como cabeleireira, quero listar meus serviços ativos de forma organizada e filtrá-los opcionalmente por categoria e/ou por trecho do nome/variação (sem distinção entre maiúsculas e minúsculas), para visualizar meu catálogo agrupado e selecionar serviços rapidamente durante o atendimento na agenda.

**Why this priority**: A consulta organizada e filtrável do catálogo próprio agiliza o atendimento diário no salão e reduz erros de seleção e precificação na agenda.

**Independent Test**: Pode ser testada de forma independente consultando a listagem sem filtros, com filtro apenas por categoria, com busca apenas por nome/variação e com ambos os filtros combinados em diferentes variações de caixa, confirmando a ordenação previsível, a restrição estrita aos serviços ativos da profissional autenticada e o retorno de lista vazia quando não houver correspondências.

**Acceptance Scenarios**:

1. **Given** múltiplos serviços ativos e inativos cadastrados para a cabeleireira autenticada em diferentes categorias e outros serviços pertencentes a outra profissional, **When** a cabeleireira solicita a listagem geral sem filtros, **Then** o sistema retorna todos e apenas os seus próprios serviços ativos, ordenados alfabeticamente por categoria e, dentro de cada categoria, por nome/variação.
2. **Given** serviços ativos cadastrados em categorias como *Corte*, *Coloração* e *Mechas* para a cabeleireira autenticada, **When** a profissional aplica o filtro por uma categoria específica variando letras maiúsculas, minúsculas ou espaços externos, **Then** o sistema retorna apenas os seus serviços ativos pertencentes à categoria informada.
3. **Given** serviços ativos com diferentes nomes/variações cadastrados para a cabeleireira autenticada, **When** a profissional informa um trecho de busca por nome/variação (com variações de caixa ou espaços externos) isoladamente ou combinado com o filtro de categoria, **Then** o sistema retorna apenas os seus serviços ativos que atendem simultaneamente aos critérios informados.
4. **Given** uma cabeleireira sem serviços cadastrados ou aplicando filtros sem correspondências, **When** a listagem é solicitada, **Then** o sistema retorna uma lista vazia sem erros.

---

### User Story 3 - Consulta Detalhada e Atualização de Serviço do Catálogo (Priority: P1)

Como cabeleireira, quero visualizar todos os dados de um serviço específico do meu catálogo e atualizar suas informações (categoria, nome/variação, preço padrão e dias de recorrência), para manter meus preços e prazos de retorno sempre atualizados sem afetar atendimentos já realizados.

**Why this priority**: Reajustes de tabela e refinamentos de categorias, nomes e prazos de recorrência ocorrem regularmente no salão e precisam ser refletidos no catálogo sem distorcer o histórico passado.

**Independent Test**: Pode ser testada de forma independente consultando os detalhes de um serviço próprio ativo pelo identificador e submetendo atualizações válidas (incluindo preenchimento ou limpeza de dias de recorrência) e inválidas, verificando a persistência das alterações, a manutenção da propriedade original e a integridade de atendimentos históricos já registrados.

**Acceptance Scenarios**:

1. **Given** um serviço ativo pertencente à cabeleireira autenticada, **When** a profissional consulta os detalhes do serviço pelo seu identificador, **Then** o sistema retorna a representação completa do serviço (identificador, categoria, nome/variação, preço padrão e dias de recorrência), sem expor estruturas internas de persistência nem dados sensíveis da conta.
2. **Given** um serviço ativo pertencente à cabeleireira autenticada, **When** a profissional envia uma atualização válida alterando categoria, nome/variação, preço padrão e/ou dias de recorrência (inclusive informando ou removendo o intervalo de recorrência), **Then** o sistema persiste as alterações mantendo a vinculação à mesma profissional e retorna os dados atualizados.
3. **Given** uma atualização válida alterando o preço padrão de um serviço que já foi utilizado em atendimentos anteriores, **When** a alteração é aplicada ao catálogo, **Then** apenas futuros atendimentos passam a utilizar o novo preço padrão como referência, permanecendo intactos todos os valores praticados já registrados nos atendimentos passados.
4. **Given** uma tentativa de atualizar um serviço próprio informando categoria ou nome/variação em branco ou acima do limite, preço padrão negativo ou inválido, ou dias de recorrência menor ou igual a zero, **When** o sistema valida a solicitação, **Then** a atualização é rejeitada com mensagens de validação padronizadas e os dados anteriores do serviço permanecem intactos.

---

### User Story 4 - Inativação Segura de Serviço Preservando Histórico (Priority: P2)

Como cabeleireira, quero remover ou inativar da minha lista ativa um serviço que não ofereço mais ou que foi cadastrado por engano, com a garantia de que eventuais atendimentos anteriores e valores financeiros já apurados permaneçam integralmente preservados.

**Why this priority**: A remoção segura fecha o ciclo de vida do catálogo e evita que a exclusão de um serviço utilizado anteriormente quebre o histórico de atendimentos ou o fechamento financeiro do salão.

**Independent Test**: Pode ser testada de forma independente inativando um serviço próprio sem atendimentos vinculados e outro já utilizado em atendimentos anteriores, confirmando que ambos deixam de aparecer nas listagens e buscas ativas enquanto os itens de atendimento e cálculos financeiros históricos permanecem intactos.

**Acceptance Scenarios**:

1. **Given** um serviço ativo pertencente à cabeleireira autenticada, **When** a profissional solicita a remoção/inativação desse serviço pelo identificador, **Then** o serviço é inativado logicamente com sucesso e deixa de aparecer em listagens, filtros e buscas ativas subsequentes.
2. **Given** um serviço ativo pertencente à cabeleireira autenticada que já possui itens de atendimento vinculados, **When** a profissional solicita sua remoção/inativação, **Then** a operação é concluída sem erro e todo o histórico de atendimentos, preços praticados, cálculos financeiros e controle de retornos vinculados permanece preservado integralmente.
3. **Given** um serviço já inativado anteriormente, **When** a cabeleireira tenta consultar seus detalhes, atualizar seus dados ou inativá-lo novamente pelo identificador, **Then** o sistema trata o registro como inexistente ou indisponível no escopo ativo da conta autenticada.

---

### User Story 5 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras (Priority: P1)

Como cabeleireira e proprietária do meu catálogo de serviços, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam operar sobre o catálogo e de que nenhuma outra profissional consiga listar, filtrar, detalhar, editar ou remover/inativar meus serviços, nem descobrir se determinado identificador pertence ao meu catálogo.

**Why this priority**: O isolamento estrito de domínio entre cabeleireiras e a exigência de credencial válida em todas as operações são regras invioláveis de segurança e privacidade da plataforma.

**Independent Test**: Pode ser testada de forma independente executando todas as operações sem credencial ou com credencial inválida/expirada, e simulando duas profissionais distintas (Profissional A e Profissional B) tentando listar, filtrar, detalhar, atualizar e remover/inativar serviços uma da outra.

**Acceptance Scenarios**:

1. **Given** qualquer operação de criação, listagem, filtragem, detalhamento, atualização ou remoção/inativação de serviço, **When** uma solicitação é enviada sem credencial de acesso, com formato inválido, com assinatura adulterada ou com prazo expirado, **Then** o sistema bloqueia a operação imediatamente como não autorizada antes de processar qualquer regra de negócio.
2. **Given** serviços cadastrados para a Profissional A e serviços cadastrados para a Profissional B (inclusive com mesmas categorias e nomes/variações), **When** a Profissional A realiza listagens, filtros por categoria ou buscas por nome/variação, **Then** apenas os serviços ativos da Profissional A são considerados e exibidos, sem qualquer vazamento de registros da Profissional B.
3. **Given** um serviço pertencente à Profissional B ou um identificador inexistente, **When** a Profissional A tenta detalhar, atualizar ou remover/inativar esse identificador, **Then** a operação é bloqueada com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais), e os dados da Profissional B permanecem completamente intactos.

---

### Edge Cases

- **Campos obrigatórios ausentes, nulos ou apenas espaços em branco**: tentativas de criar ou atualizar um serviço sem `categoria`, `nome/variação` ou `preço padrão`, ou com textos contendo apenas espaços, devem ser rejeitadas na validação de entrada com mensagens claras e padronizadas.
- **Excesso de tamanho nos campos textuais**: valores de `categoria` ou `nome/variação` acima de 150 caracteres devem ser rejeitados de forma controlada pela validação.
- **Valores limites e formato monetário do preço padrão**: preço padrão igual a zero (`0,00`, útil para avaliações ou cortesias) deve ser aceito; valores negativos, com mais de duas casas decimais ou acima de oito dígitos inteiros devem ser rejeitados pela validação sem arredondamentos silenciosos.
- **Dias de recorrência opcional e valores limites**: omitir ou informar valor nulo para `dias de recorrência` deve ser aceito (inclusive na atualização, permitindo limpar um valor antes preenchido); valores menores ou iguais a zero ou não inteiros devem ser rejeitados de forma padronizada.
- **Filtros vazios, apenas espaços ou combinados**: parâmetros de categoria ou busca ausentes ou compostos apenas por espaços devem ser tratados como não informados; quando ambos forem informados, o resultado deve satisfazer os dois critérios em conjunto; quando não houver correspondências, deve retornar lista vazia.
- **Tentativa de falsificação de proprietária**: qualquer identificador de cabeleireira enviado nos dados de entrada ou parâmetros da solicitação deve ser ignorado, prevalecendo sempre a identidade extraída da credencial autenticada.
- **Acesso cruzado, identificador inexistente ou serviço inativado**: solicitações de detalhamento, atualização ou remoção/inativação para um identificador inexistente, já inativado ou pertencente a outra cabeleireira devem produzir resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada.
- **Preservação histórica após reajuste de preço**: alterar o preço padrão de um serviço já utilizado em atendimentos anteriores nunca deve alterar os valores já registrados nos itens desses atendimentos.
- **Serviços semelhantes entre profissionais distintas ou na mesma conta**: duas cabeleireiras diferentes podem manter serviços com exatamente a mesma categoria e nome/variação de forma totalmente independente; na mesma conta, serviços com nomes parecidos ou variações próximas não devem sofrer bloqueio inesperado.
- **Corpo de solicitação malformado ou tipos incompatíveis**: cargas ilegíveis ou com formato incompatível para preço ou recorrência devem ser tratadas de forma padronizada como erro de entrada do solicitante, sem vazar detalhes internos do servidor.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE permitir que uma cabeleireira autenticada cadastre um novo serviço no catálogo informando os campos obrigatórios (`categoria`, `nome/variação` e `preço padrão`) e o campo opcional (`dias de recorrência`), retornando os dados estruturados do serviço criado com seu identificador único.
- **FR-002**: O sistema DEVE vincular automaticamente todo novo serviço exclusivamente à cabeleireira autenticada obtida a partir do contexto único de identidade do domínio de Acesso/Conta, ignorando qualquer identificador de profissional eventualmente enviado nos dados ou parâmetros da solicitação.
- **FR-003**: O sistema DEVE validar os dados de entrada na criação e na atualização de serviços, exigindo `categoria` não vazia (até 150 caracteres), `nome/variação` não vazio (até 150 caracteres), `preço padrão` obrigatório como valor monetário exato maior ou igual a zero (até 8 dígitos inteiros e 2 casas decimais) e `dias de recorrência` opcional (quando informado, número inteiro positivo maior ou igual a 1), rejeitando entradas inválidas com mensagens claras e padronizadas.
- **FR-004**: O sistema DEVE permitir que a cabeleireira autenticada liste exclusivamente seus próprios serviços ativos em ordenação previsível (ordem alfabética por `categoria` e, em seguida, por `nome/variação`, sem distinção entre maiúsculas e minúsculas).
- **FR-005**: O sistema DEVE oferecer filtros opcionais na listagem por `categoria` (correspondência sem distinção entre maiúsculas e minúsculas, desconsiderando espaços externos) e por trecho do `nome/variação` (correspondência parcial sem distinção entre maiúsculas e minúsculas, desconsiderando espaços externos), aplicáveis isoladamente ou em conjunto e restritos estritamente aos serviços ativos da cabeleireira autenticada, retornando lista vazia quando não houver correspondências.
- **FR-006**: O sistema DEVE permitir que a cabeleireira autenticada consulte os dados completos de um serviço ativo específico pelo identificador, exclusivamente quando esse serviço pertencer ao seu domínio.
- **FR-007**: O sistema DEVE permitir que a cabeleireira autenticada atualize os dados do serviço (`categoria`, `nome/variação`, `preço padrão` e `dias de recorrência`, incluindo preenchimento ou limpeza do campo opcional de recorrência) de um serviço ativo pertencente ao seu domínio, preservando a propriedade original da conta.
- **FR-008**: A atualização do `preço padrão` de um serviço no catálogo DEVE aplicar-se apenas a registros futuros e nunca modificar os preços praticados já gravados em atendimentos anteriores.
- **FR-009**: O sistema DEVE permitir que a cabeleireira autenticada remova/inative um serviço ativo pertencente ao seu domínio por meio de inativação lógica uniforme, excluindo-o das listagens, filtros, buscas e operações ativas subsequentes enquanto preserva integralmente quaisquer itens de atendimento históricos, valores financeiros e referências de recorrência vinculados a atendimentos passados.
- **FR-010**: O sistema DEVE exigir credencial autenticada válida em todas as operações do catálogo de serviços, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio.
- **FR-011**: O sistema DEVE aplicar isolamento estrito de domínio em todas as operações de consulta, filtragem, busca, criação, atualização e remoção/inativação de serviços, filtrando explicitamente todas as operações pela identificação da cabeleireira proprietária.
- **FR-012**: O sistema DEVE bloquear tentativas de detalhar, atualizar ou remover/inativar um identificador pertencente a outra cabeleireira, um identificador inexistente ou um serviço já inativado com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais, em consonância com o padrão adotado em `[S2-01]` e `[S2-02]`), mantendo os registros de outras profissionais inalterados.
- **FR-013**: O sistema DEVE utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência em todas as operações do catálogo de serviços, sem nunca expor diretamente entidades de persistência ou dados internos da conta.
- **FR-014**: O sistema DEVE tratar de forma global e padronizada todos os fluxos de erro previstos (falhas de validação, credenciais ausentes ou inválidas, carga malformada e recursos não encontrados/indisponíveis), sem expor rastreamentos internos e sem produzir falhas internas inesperadas do servidor.
- **FR-015**: O domínio de Catálogo DEVE reutilizar diretamente os mecanismos de resolução da cabeleireira autenticada e de verificação de propriedade fornecidos pelo domínio de Acesso/Conta, sem duplicar lógica de leitura ou validação de credenciais.
- **FR-016**: A entrega DEVE preservar integralmente a organização modular existente do servidor nos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), mantendo todos os artefatos de gerenciamento de serviços encapsulados dentro do domínio de Catálogo.

### Key Entities

- **Serviço do Catálogo** (domínio de Catálogo): Representa um serviço e sua variação oferecidos no salão sob responsabilidade exclusiva de uma cabeleireira. Atributos essenciais: identificador único, referência obrigatória à `Usuária` proprietária, `categoria` (obrigatória, até 150 caracteres), `nome/variação` (obrigatório, até 150 caracteres), `preço padrão` (obrigatório, valor monetário exato não negativo com precisão de centavos), `dias de recorrência` (opcional, número inteiro positivo indicando o prazo sugerido para retorno) e estado de atividade (indica se o serviço está ativo no catálogo ou inativado logicamente).
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada resolvida exclusivamente a partir do contexto de segurança da solicitação, definindo a fronteira estrita de propriedade dos serviços do catálogo.
- **Item de Atendimento Vinculado** (domínio de Agenda, referência de integridade): Registro histórico de execução de um serviço em um atendimento, que preserva o preço praticado na ocasião e permanece íntegro mesmo quando o serviço é reajustado ou inativado logicamente no catálogo.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos fluxos de criação, listagem, filtragem, detalhamento, atualização e inativação de serviços funcionam de ponta a ponta para uma cabeleireira autenticada operando exclusivamente sobre seus próprios serviços ativos.
- **SC-002**: 100% das solicitações com dados inválidos (campos obrigatórios ausentes ou em branco, limites de tamanho excedidos, preço padrão negativo ou com formato inválido, dias de recorrência inválido ou carga malformada) recebem respostas claras e padronizadas de erro de validação, com 0 falhas internas inesperadas do servidor.
- **SC-003**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das tentativas de acesso cruzado (listagem, filtragem, busca, detalhamento, atualização e inativação de serviços de outra profissional) são bloqueadas com 0 vazamentos de dados, 0 indícios de existência de registros alheios e 0 alterações indevidas em dados de terceiros.
- **SC-004**: 100% dos filtros por categoria e buscas parciais por nome/variação (isolados ou combinados e em diferentes combinações de maiúsculas e minúsculas) retornam exatamente o subconjunto correspondente de serviços ativos da profissional autenticada em menos de 1 segundo para um catálogo típico de salão (até 500 serviços por profissional).
- **SC-005**: 100% das operações de catálogo enviadas sem credencial válida são bloqueadas antes de alcançar qualquer regra de negócio.
- **SC-006**: 100% das atualizações de preço padrão e inativações de serviços que possuem itens de atendimento históricos vinculados preservam integralmente os valores praticados passados e a apuração financeira histórica enquanto refletem o catálogo ativo atualizado, mantendo 100% de aderência à separação modular dos cinco domínios do sistema.

## Assumptions

- Esta especificação apoia-se integralmente na modelagem de domínio entregue em `001-entidades-dominio`, no mecanismo de autenticação sem estado, resolução da profissional autenticada e política anti-enumeração entregues em `002-autenticacao-jwt-isolamento` (`[S2-01]`) e nos padrões de isolamento e ciclo de vida consolidados em `003-crud-clientes-isolamento` (`[S2-02]`).
- Adota-se a inativação lógica (desativação do serviço no catálogo sem exclusão física) como estratégia uniforme para remoção de serviços, garantindo que a cabeleireira possa retirar serviços do catálogo ativo mesmo quando já existam itens de atendimento vinculados, sem comprometer o histórico de atendimentos, a preservação de preços praticados, a apuração financeira 60/40 nem o cálculo de retornos pendentes. Fluxos de reativação ou consulta a serviços inativos ficam fora do escopo deste card.
- Em consistência com os cards `[S2-01]` e `[S2-02]`, qualquer tentativa de detalhar, atualizar ou inativar um serviço pertencente a outra cabeleireira, inexistente ou já inativado recebe tratamento uniforme de recurso indisponível ou inexistente no escopo da conta autenticada, evitando enumeração de identificadores entre profissionais.
- Os valores informados para `categoria` e `nome/variação` têm espaços extras removidos nas extremidades ao persistir; categorias permanecem como texto livre estruturado pela profissional (sem lista fixa fechada em código), permitindo que cada cabeleireira organize livremente seus grupos de serviços (como *Corte*, *Coloração*, *Mechas*, entre outros).
- A listagem padrão retorna todos os serviços ativos da cabeleireira autenticada ordenados alfabeticamente por `categoria` e depois por `nome/variação` (sem distinção entre maiúsculas e minúsculas), volume adequado para a operação diária de um salão no MVP sem exigir paginação complexa nesta entrega.
- O campo `dias de recorrência` é opcional (permitindo serviços avulsos sem recorrência programada) e aceita apenas inteiros positivos quando informado; seu consumo para sugestão automática de retornos pendentes pertence a cards posteriores do domínio de Agenda previstos na constituição do projeto.
- Serviços com mesma categoria e nome/variação são totalmente permitidos entre contas de cabeleireiras distintas (independência total entre domínios) e também não são bloqueados dentro da mesma conta, permitindo variações ou ajustes operacionais sem conflitos inesperados.
