# Feature Specification: Autenticação Stateless e Isolamento de Domínio por Cabeleireira

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-11  
**Status**: Draft  
**Input**: User description: "Implementar o card [S2-01] — Autenticação Stateless com Spring Security, JWT e Isolamento de Domínio por Cabeleireira no backend do projeto Software da Juju..."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Autenticação Segura da Cabeleireira e Emissão de Credencial de Acesso (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero entrar no sistema informando meu e-mail e minha senha para receber uma credencial de acesso assinada com prazo de validade configurável, garantindo que meus dados sejam acessados apenas por mim e que falhas de login não revelem informações sensíveis.

**Why this priority**: Sem a autenticação segura da profissional e a emissão da credencial contendo sua identidade, nenhuma operação protegida do salão pode ser executada com confiança.

**Independent Test**: Pode ser testada de forma independente enviando solicitações de autenticação com credenciais válidas (verificando a emissão da credencial assinada com identidade e expiração configurável e sem expor senha ou resumo criptográfico) e com credenciais inválidas (verificando rejeição uniforme para e-mail inexistente ou senha incorreta).

**Acceptance Scenarios**:

1. **Given** uma conta de cabeleireira ativa previamente cadastrada com e-mail e senha protegida por algoritmo criptográfico unidirecional, **When** a profissional envia suas credenciais válidas para autenticação, **Then** o sistema emite uma credencial de acesso assinada contendo a identificação única da profissional e um prazo de expiração configurável, sem retornar a senha nem sua representação protegida.
2. **Given** uma solicitação de autenticação com e-mail inexistente ou com senha incorreta para uma conta existente, **When** o sistema valida as credenciais, **Then** a solicitação é rejeitada como não autorizada com mensagem uniforme e genérica, sem indicar se o e-mail está cadastrado ou se a divergência ocorreu na senha.
3. **Given** uma conta autenticada que consulta seus próprios dados básicos de perfil, **When** a consulta é processada utilizando a credencial válida, **Then** o sistema retorna apenas as informações de exibição permitidas da profissional (identificador, nome e e-mail), omitindo qualquer dado sensível de senha.

---

### User Story 2 - Proteção Padrão das Operações de Negócio e Validação Sem Estado (Priority: P1)

Como responsável pela segurança da plataforma, quero que todas as operações de negócio exijam uma credencial válida e verificada a cada solicitação, sem manter estado de sessão no servidor, bloqueando qualquer tentativa sem credencial, com credencial adulterada ou expirada.

**Why this priority**: A proteção padrão sem estado impede acesso anônimo ou forjado às informações sensíveis de clientes, agenda e finanças do salão.

**Independent Test**: Pode ser testada de forma independente realizando solicitações para operações protegidas sem credencial, com credencial malformada, com assinatura inválida e com credencial expirada, confirmando o bloqueio imediato, além de validar o acesso livre apenas aos pontos de entrada públicos estritamente necessários.

**Acceptance Scenarios**:

1. **Given** qualquer operação protegida de negócio ou consulta autenticada de perfil, **When** uma solicitação é enviada sem credencial de acesso, **Then** o sistema bloqueia a operação imediatamente como não autorizada.
2. **Given** uma solicitação portando credencial malformada, com assinatura adulterada ou cujo prazo de validade já expirou, **When** a camada de segurança verifica a solicitação, **Then** o acesso é negado sem processar qualquer regra de negócio e sem depender de sessão armazenada no servidor.
3. **Given** os pontos de entrada públicos estritamente necessários para autenticação (e, quando habilitado, cadastro ou documentação em ambiente local), **When** uma solicitação sem credencial acessa esses pontos públicos, **Then** o sistema permite o processamento conforme suas regras específicas, mantendo todo o restante do sistema protegido por padrão.

---

### User Story 3 - Isolamento Estrito de Domínio Entre Cabeleireiras (Priority: P1)

Como cabeleireira, quero ter a garantia absoluta de que todos os clientes, serviços do catálogo, atendimentos, itens praticados e despesas que eu crio, consulto, altero ou excluo pertençam exclusivamente à minha conta, sem que outra profissional consiga visualizar, adivinhar a existência ou modificar meus registros.

**Why this priority**: O isolamento estrito de domínio por profissional é princípio inviolável do produto; qualquer vazamento ou interferência cruzada compromete a privacidade das clientes e os dados financeiros do salão.

**Independent Test**: Pode ser testada de forma independente com duas profissionais autenticadas simultaneamente (Profissional A e Profissional B), verificando que listagens, criações e operações por identificador (detalhar, atualizar, concluir, cancelar, excluir) operam apenas nos registros da proprietária e bloqueiam qualquer acesso cruzado tratando registros alheios como inexistentes ou indisponíveis no escopo da conta.

**Acceptance Scenarios**:

1. **Given** registros de `Cliente`, `Serviço`, `Atendimento` (com `Item de Atendimento`) e `Despesa` pertencentes à Profissional A e outros pertencentes à Profissional B, **When** a Profissional A solicita listagens ou consultas, **Then** o sistema retorna estritamente os registros vinculados à Profissional A, omitindo integralmente os dados da Profissional B.
2. **Given** uma Profissional A autenticada criando um novo registro de negócio e enviando, intencionalmente ou por engano, o identificador de outra profissional nos dados de entrada ou parâmetros da solicitação, **When** o registro é criado, **Then** o sistema ignora o identificador externo e vincula automaticamente a propriedade do registro à Profissional A extraída da credencial autenticada.
3. **Given** um registro existente (como uma cliente, serviço, atendimento, item de atendimento ou despesa) pertencente à Profissional B, **When** a Profissional A tenta detalhar, atualizar, concluir, cancelar ou excluir esse registro usando seu identificador, **Then** a operação é bloqueada com resposta uniforme de recurso indisponível ou inexistente no escopo da conta autenticada (prevenindo enumeração de identificadores) e o registro da Profissional B permanece intacto.
4. **Given** os módulos de negócio (Clientes, Catálogo, Agenda e Financeiro), **When** qualquer operação precisa identificar a profissional logada, **Then** essa identificação é obtida por meio de um contexto único e reutilizável da profissional autenticada mantido pelo domínio de Acesso/Conta, sem acoplamento direto a detalhes de transporte.

---

### User Story 4 - Provisionamento e Cadastro Controlado de Múltiplas Profissionais (Priority: P2)

Como administradora técnica do ambiente ou nova cabeleireira autorizada, quero contar com mecanismos seguros de cadastro controlado e de provisionamento inicial externo de contas, permitindo operar múltiplos perfis independentes sem credenciais fixas no código-fonte.

**Why this priority**: Permite testar, implantar e utilizar múltiplas contas independentes de profissionais em desenvolvimento e produção sem expor segredos ou senhas fixas no repositório.

**Independent Test**: Pode ser testada de forma independente cadastrando múltiplas contas distintas (quando habilitado por configuração) e executando a inicialização com contas iniciais fornecidas via variáveis de ambiente externas (verificando idempotência em reinicializações e ausência de credenciais fixas embutidas).

**Acceptance Scenarios**:

1. **Given** o cadastro controlado habilitado por configuração externa de ambiente e dados válidos de uma nova profissional (nome, e-mail inédito e senha forte), **When** a solicitação de cadastro é enviada, **Then** a nova conta é criada com senha armazenada exclusivamente em formato criptográfico unidirecional e e-mail normalizado, pronta para autenticar de forma independente.
2. **Given** variáveis de ambiente externas definindo contas iniciais de profissionais para provisionamento na inicialização, **When** o sistema inicia pela primeira vez e em reinicializações posteriores, **Then** as contas configuradas são criadas uma única vez de forma idempotente caso ainda não existam, sem duplicar registros nem exigir credenciais fixas no código-fonte.
3. **Given** um ambiente configurado com o cadastro aberto desabilitado, **When** uma solicitação pública tenta cadastrar uma nova conta, **Then** o sistema bloqueia a criação da conta preservando a autenticação normal das contas já existentes.

---

### User Story 5 - Acesso Seguro a Partir da Aplicação Cliente em Ambiente Local e Produção (Priority: P2)

Como usuária acessando o aplicativo cliente no navegador tanto em ambiente local quanto no endereço de produção publicado, quero que minhas solicitações autenticadas sejam aceitas pelo servidor sem bloqueios de origem cruzada, enquanto origens desconhecidas permanecem bloqueadas.

**Why this priority**: Sem a liberação explícita das origens autorizadas da aplicação cliente, a interface web não consegue enviar credenciais de autenticação nem consumir os dados protegidos em desenvolvimento ou produção.

**Independent Test**: Pode ser testada de forma independente simulando solicitações de origem cruzada vindas de uma origem autorizada configurada no ambiente (local e produção) e de uma origem não autorizada, verificando a permissão dos métodos e da transmissão da credencial de autorização apenas para as origens configuradas.

**Acceptance Scenarios**:

1. **Given** uma lista de origens permitidas configurada exclusivamente por variável de ambiente (incluindo o endereço local de desenvolvimento e o endereço de produção da aplicação cliente), **When** a aplicação cliente realiza solicitações de verificação prévia ou autenticadas portando sua credencial de acesso, **Then** o servidor autoriza a origem configurada, os métodos de operação necessários e o envio da credencial de autorização.
2. **Given** uma solicitação vinda de uma origem não incluída na configuração externa de origens permitidas, **When** o servidor avalia a política entre origens, **Then** a origem não autorizada não recebe permissão de acesso cruzado.

---

### Edge Cases

- **Variações de capitalização e espaços no e-mail**: tentativas de cadastro ou autenticação com espaços antes/depois do e-mail ou letras maiúsculas/minúsculas mistas devem normalizar o endereço de forma consistente, impedindo contas duplicadas com o mesmo e-mail e garantindo reconhecimento no login.
- **Dados de entrada ausentes ou inválidos**: ausência de e-mail, senha vazia, e-mail fora de formato válido ou nome ausente no cadastro devem retornar rejeição clara de validação sem causar falha interna do sistema.
- **Credencial expirada no limite de validade ou com assinatura alterada**: qualquer modificação na carga útil, assinatura ou vencimento exato do prazo de validade deve invalidar imediatamente a credencial.
- **Credencial válida para conta removida posteriormente**: se a conta da profissional for excluída após a emissão da credencial, o uso subsequente dessa credencial deve ser bloqueado como não autorizado sem gerar erro inesperado.
- **Tentativa de falsificação de propriedade nos dados enviados**: mesmo que o solicitante inclua identificadores de proprietária no corpo ou em parâmetros da requisição, o sistema deve descartar esses valores e usar exclusivamente a identidade extraída da credencial autenticada.
- **Ausência ou fragilidade do segredo de assinatura na inicialização**: se o segredo de assinatura não estiver configurado externamente ou não atender ao tamanho mínimo seguro, o sistema deve recusar iniciar em vez de utilizar um segredo padrão fixo no código.
- **Múltiplas origens autorizadas configuradas simultaneamente**: o sistema deve suportar múltiplas origens separadas na configuração externa (por exemplo, ambiente local e ambiente publicado de produção) sem comprometer o bloqueio a domínios de terceiros.
- **Tentativa de cadastro duplicado com mesmo e-mail**: cadastrar uma segunda conta com e-mail já existente deve falhar de maneira controlada e clara, sem sobrescrever a conta original nem vazar dados da usuária cadastrada.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE representar a conta autenticável da cabeleireira (`Usuária`) no domínio de Acesso/Conta contendo identificador único, nome obrigatório, e-mail obrigatório e único, senha armazenada exclusivamente em formato criptográfico unidirecional irreversível e carimbo de data/hora de criação.
- **FR-002**: O sistema DEVE suportar múltiplas contas independentes de cabeleireiras sem quaisquer credenciais, senhas ou segredos fixos no código-fonte ou em arquivos de configuração versionados, oferecendo suporte a cadastro controlado (habilitável por configuração externa de ambiente) e provisionamento inicial opcional e idempotente via variáveis de ambiente.
- **FR-003**: O sistema DEVE validar os dados de entrada na autenticação e no cadastro, normalizando o endereço de e-mail (remoção de espaços externos e padronização de caixa) e garantindo unicidade de e-mail entre contas.
- **FR-004**: O sistema DEVE disponibilizar um ponto de entrada público de autenticação que valide e-mail e senha e emita uma credencial de acesso assinada com prazo de expiração configurável por variável de ambiente, contendo a identificação da cabeleireira autenticada.
- **FR-005**: O sistema DEVE rejeitar tentativas de autenticação com credenciais inválidas (e-mail inexistente ou senha incorreta) com resposta uniforme de acesso não autorizado, sem revelar qual campo divergiu e sem expor dados sensíveis da conta.
- **FR-006**: O sistema DEVE validar a credencial de acesso a cada solicitação de forma totalmente sem estado, sem criar ou consultar sessões de servidor.
- **FR-007**: O sistema DEVE proteger todas as operações de negócio por padrão, mantendo acessíveis sem credencial apenas os pontos de entrada públicos explicitamente autorizados (autenticação e, quando configurados pelo ambiente, cadastro controlado e documentação local).
- **FR-008**: O sistema DEVE rejeitar imediatamente qualquer solicitação para operação protegida que esteja sem credencial de acesso, com formato inválido, com assinatura inválida, com prazo expirado ou vinculada a uma conta inexistente/removida.
- **FR-009**: O domínio de Acesso/Conta DEVE fornecer um mecanismo único e reutilizável para os módulos de Clientes, Catálogo, Agenda e Financeiro resolverem a identificação da cabeleireira autenticada exclusivamente a partir da credencial verificada, ignorando qualquer identificador de profissional enviado pelo cliente nos parâmetros ou no corpo da solicitação.
- **FR-010**: O sistema DEVE garantir isolamento estrito de domínio (propriedade por cabeleireira) em todas as operações sobre `Cliente`, `Serviço`, `Atendimento` (incluindo seus `Item de Atendimento`) e `Despesa`, assegurando que:
  - Listagens e consultas retornem exclusivamente registros da cabeleireira autenticada;
  - Criações associem automaticamente a cabeleireira autenticada como proprietária do novo registro;
  - Operações por identificador (detalhar, atualizar, concluir, cancelar, excluir) validem a propriedade do registro e bloqueiem o acesso a registros de outra profissional tratando o recurso como indisponível ou inexistente no escopo da conta autenticada (prevenindo enumeração de recursos).
- **FR-011**: O sistema DEVE expor um meio autenticado para consulta dos dados básicos da própria cabeleireira logada utilizando estruturas de entrada e saída desacopladas das entidades de persistência.
- **FR-012**: O sistema DEVE aplicar política de acesso entre origens parametrizada exclusivamente por variável de ambiente, permitindo o acesso da aplicação cliente em ambiente local e em produção com suporte aos métodos de operação necessários e ao envio da credencial de autorização, mantendo bloqueadas origens não autorizadas.
- **FR-013**: O sistema DEVE ler exclusivamente de variáveis de ambiente externas (sem valores secretos versionados) o segredo de assinatura da credencial, o tempo de expiração e as origens permitidas, recusando iniciar caso o segredo obrigatório esteja ausente ou inválido.
- **FR-014**: A entrega DEVE preservar integralmente a organização modular do servidor nos cinco domínios existentes (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro), mantendo todos os artefatos de autenticação, validação de credencial, resolução da profissional autenticada e política de origens devidamente encapsulados no domínio de Acesso/Conta.

### Key Entities

- **Usuária (Profissional / Cabeleireira)**: Representa a conta autenticável e proprietária de um domínio isolado no salão. Atributos essenciais: identificador único, nome, e-mail único normalizado, resumo criptográfico unidirecional da senha e data/hora de criação.
- **Credencial de Acesso Assinada**: Artefato autossuficiente emitido após autenticação bem-sucedida, contendo a identificação da cabeleireira autenticada, instante de emissão e prazo de expiração verificáveis por assinatura criptográfica baseada em segredo externo.
- **Contexto da Profissional Autenticada**: Abstração fornecida pelo domínio de Acesso/Conta aos demais módulos de negócio para obtenção confiável da identidade da cabeleireira corrente durante o processamento de uma solicitação.
- **Entidades de Domínio com Propriedade**: `Cliente`, `Serviço`, `Atendimento`, `Item de Atendimento` (propriedade herdada via `Atendimento`) e `Despesa`, cujas operações de consulta, criação, alteração e exclusão ficam estritamente restritas ao escopo da `Usuária` proprietária.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das solicitações de autenticação com credenciais válidas emitem uma credencial assinada válida contendo a identidade correta da cabeleireira, enquanto 100% das tentativas com e-mail inexistente ou senha incorreta recebem rejeição uniforme de acesso não autorizado sem distinção da causa e sem vazar informações sensíveis.
- **SC-002**: 100% das solicitações a operações protegidas enviadas sem credencial, com formato inválido, com assinatura adulterada ou com validade expirada são bloqueadas antes de alcançar qualquer regra de negócio, com zero criação de sessão no servidor.
- **SC-003**: Em cenários automatizados com múltiplas profissionais independentes, 100% das operações de listagem, leitura detalhada, criação, edição, alteração de estado e exclusão respeitam o isolamento estrito de domínio, resultando em 0 vazamentos de dados ou modificações cruzadas entre cabeleireiras.
- **SC-004**: 100% das criações de registros atribuem a propriedade à cabeleireira extraída da credencial autenticada, ignorando com sucesso 100% das tentativas de envio de identificador de outra profissional no corpo ou nos parâmetros da requisição.
- **SC-005**: 100% das origens declaradas na configuração externa de ambiente (local e produção) obtêm permissão para os métodos necessários e envio da credencial de autorização, enquanto origens não listadas permanecem bloqueadas.
- **SC-006**: 0 segredos, senhas ou chaves de assinatura são versionados no código-fonte ou em arquivos de configuração padrão, e 100% da estrutura modular dos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro) é preservada sem introdução de módulos paralelos.

## Assumptions

- Esta especificação apoia-se integralmente nas seis entidades de domínio, vínculos de propriedade (`Usuária` proprietária) e esquema inicial versionado já entregues na especificação anterior (`001-entidades-dominio`).
- O escopo do card `[S2-01]` concentra-se na camada de autenticação sem estado, proteção padrão das operações, política de acesso entre origens, mecanismo reutilizável de resolução da profissional autenticada no módulo de acesso e garantias verificáveis (incluindo testes automatizados) de isolamento de domínio entre cabeleireiras; os fluxos completos de gerenciamento de clientes, catálogo, agenda e financeiro serão expostos nos cards subsequentes utilizando o contexto de propriedade definido aqui.
- Para operações por identificador em registros pertencentes a outra profissional, adota-se o comportamento de tratar o recurso como inexistente ou indisponível no escopo da conta autenticada (prevenindo descoberta de identificadores válidos de outras cabeleireiras), aceitando alternativamente bloqueio explícito de acesso negado quando aplicável ao contexto sem vazar dados do proprietário real.
- Para permitir múltiplas cabeleireiras independentes sem credenciais fixas no código e sem introduzir um papel administrativo separado no MVP, adota-se a combinação de cadastro controlado (habilitável por configuração de ambiente) com provisionamento inicial opcional e idempotente via variáveis de ambiente.
- Caso o tempo de expiração da credencial não seja sobrescrito no ambiente, assume-se um valor padrão razoável de 24 horas para operação contínua no salão ao longo do dia de trabalho; renovação automática de credencial e recuperação de senha por e-mail não fazem parte deste card.
- Todas as contas autenticadas no MVP compartilham o mesmo nível de acesso funcional (profissional cabeleireira proprietária exclusivamente do próprio domínio de dados).
