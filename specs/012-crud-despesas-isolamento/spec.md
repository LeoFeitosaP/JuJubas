# Feature Specification: Gestão Completa de Despesas do Salão com Isolamento de Domínio

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-24  
**Status**: Draft  
**Input**: User description: "Implementar o card [S4-03] — CRUD completo de Despesas do Salão no domínio Financeiro com isolamento de domínio por cabeleireira no projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Registro de Nova Despesa Operacional no Domínio da Cabeleireira (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero registrar despesas operacionais do meu salão informando descrição, valor monetário exato, data e categoria, para manter o controle fiel dos custos da minha operação vinculado exclusivamente à minha conta profissional.

**Why this priority**: O registro preciso das despesas operacionais é a base indispensável para o controle financeiro diário e pré-requisito direto para o fechamento financeiro e apuração do saldo líquido do período (`[S4-04]`).

**Independent Test**: Pode ser testada de forma independente enviando solicitações autenticadas de cadastro com dados válidos e com dados inválidos, verificando a persistência vinculada exclusivamente à profissional autenticada, o retorno da representação estruturada da despesa criada (com precisão de centavos) e a rejeição padronizada de entradas inválidas.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada informando descrição não vazia (até 255 caracteres), valor monetário estritamente positivo com precisão de centavos (a partir de `0,01`), data de calendário válida e categoria não vazia (até 100 caracteres), **When** a profissional solicita o registro da despesa, **Then** o sistema cria o registro vinculado exclusivamente à cabeleireira autenticada e retorna todos os dados estruturados da despesa criada (identificador único, descrição, valor, data e categoria).
2. **Given** uma solicitação de registro com descrição ou categoria ausentes, nulas, apenas espaços em branco ou acima do limite permitido, valor ausente, igual a zero, negativo, com mais de duas casas decimais ou acima de oito dígitos inteiros, ou data ausente ou malformada, **When** o sistema valida os dados de entrada, **Then** o cadastro é rejeitado com mensagens de erro de validação claras e padronizadas, sem criar o registro e sem gerar falha interna inesperada.
3. **Given** uma cabeleireira autenticada enviando, intencionalmente ou por engano, o identificador de outra profissional nos dados de entrada ou parâmetros ao registrar uma despesa, **When** o cadastro é processado, **Then** o sistema ignora qualquer referência externa de propriedade e vincula a nova despesa exclusivamente à cabeleireira extraída da credencial autenticada.

---

### User Story 2 - Listagem e Filtragem de Despesas Próprias por Período e Categoria (Priority: P1)

Como cabeleireira, quero listar minhas despesas em ordem da mais recente para a mais antiga e filtrá-las opcionalmente por período (data inicial e/ou data final) e/ou por categoria, para acompanhar gastos específicos, conferir lançamentos mensais e preparar o fechamento financeiro do salão.

**Why this priority**: A consulta organizada e filtrável por período e categoria permite auditar custos operacionais rapidamente e sustenta diretamente a conferência do fechamento do período.

**Independent Test**: Pode ser testada de forma independente consultando a listagem sem filtros, apenas com data inicial, apenas com data final, com intervalo completo, apenas com categoria (variando maiúsculas, minúsculas e espaços externos) e com filtros combinados, confirmando a ordenação decrescente por data, a rejeição de períodos inconsistentes, o isolamento estrito entre profissionais e o retorno de lista vazia quando não houver correspondências.

**Acceptance Scenarios**:

1. **Given** múltiplas despesas cadastradas em datas distintas (incluindo lançamentos na mesma data) para a cabeleireira autenticada e outras despesas pertencentes a outra profissional, **When** a cabeleireira solicita a listagem geral sem filtros, **Then** o sistema retorna todas e apenas as suas próprias despesas, ordenadas pela data da mais recente para a mais antiga, com desempate determinístico pelo maior identificador primeiro para despesas na mesma data.
2. **Given** despesas cadastradas em diferentes datas e categorias para a cabeleireira autenticada, **When** a profissional informa data inicial e/ou data final válidas (com limites inclusivos), **Then** o sistema retorna apenas as suas despesas cuja data esteja dentro do intervalo solicitado, suportando o uso isolado de apenas data inicial, apenas data final ou ambos os limites em conjunto.
3. **Given** despesas cadastradas em categorias como *Produtos*, *Aluguel*, *Energia* e *Marketing*, **When** a profissional aplica filtro por categoria (com variações de maiúsculas, minúsculas ou espaços externos) isoladamente ou combinado com filtro de período, **Then** o sistema retorna apenas as suas despesas que atendem simultaneamente a todos os critérios informados.
4. **Given** uma solicitação de listagem em que a data inicial informada é posterior à data final (ou contém data malformada), **When** o sistema valida os filtros, **Then** a consulta é rejeitada com mensagem clara e padronizada de erro de validação, sem gerar falha interna inesperada.
5. **Given** uma cabeleireira sem despesas cadastradas ou aplicando filtros sem correspondências, **When** a listagem é solicitada, **Then** o sistema responde com sucesso retornando uma lista vazia.

---

### User Story 3 - Consulta Detalhada e Atualização de Despesa Própria (Priority: P1)

Como cabeleireira, quero visualizar todos os dados de uma despesa específica da minha conta e atualizar sua descrição, valor, data e categoria, para corrigir lançamentos equivocados ou ajustar valores e datas com segurança.

**Why this priority**: Lançamentos manuais podem conter erros de digitação de valor, data ou categoria; detalhar e editar despesas próprias garante exatidão contábil para o fechamento financeiro do salão.

**Independent Test**: Pode ser testada de forma independente consultando os detalhes de uma despesa própria pelo identificador e submetendo atualizações válidas e inválidas, verificando a persistência exata das alterações, a preservação da propriedade original e a integridade dos dados anteriores quando a validação falhar.

**Acceptance Scenarios**:

1. **Given** uma despesa pertencente à cabeleireira autenticada, **When** a profissional consulta os detalhes da despesa pelo seu identificador, **Then** o sistema retorna a representação completa da despesa (identificador, descrição, valor, data e categoria), sem expor estruturas internas de persistência nem dados sensíveis da conta.
2. **Given** uma despesa pertencente à cabeleireira autenticada, **When** a profissional envia uma atualização válida alterando descrição, valor, data e/ou categoria, **Then** o sistema persiste as alterações preservando a vinculação à mesma profissional e retorna os dados atualizados com precisão monetária de centavos.
3. **Given** uma tentativa de atualizar uma despesa própria informando descrição ou categoria em branco ou acima do limite, valor zero, negativo ou com precisão inválida, ou data ausente ou malformada, **When** o sistema valida a solicitação, **Then** a atualização é rejeitada com mensagens de validação padronizadas e os dados anteriores da despesa permanecem intactos.

---

### User Story 4 - Exclusão Segura de Despesa Própria (Priority: P2)

Como cabeleireira, quero excluir definitivamente uma despesa registrada por engano na minha conta, para que ela deixe de aparecer nas minhas consultas e não abata indevidamente o saldo líquido nos fechamentos financeiros futuros.

**Why this priority**: Completa o ciclo de vida das despesas e evita distorções no saldo líquido do salão causadas por lançamentos duplicados ou incorretos.

**Independent Test**: Pode ser testada de forma independente excluindo uma despesa própria pelo identificador e verificando a remoção definitiva, o desaparecimento imediato nas listagens seguintes e o tratamento uniforme de recurso inexistente em novas tentativas de consulta, edição ou exclusão do mesmo identificador.

**Acceptance Scenarios**:

1. **Given** uma despesa pertencente à cabeleireira autenticada, **When** a profissional solicita a exclusão dessa despesa pelo identificador, **Then** o registro é removido definitivamente com sucesso e deixa de aparecer nas listagens e filtros subsequentes, deixando também de compor o abatimento em futuros fechamentos financeiros do período.
2. **Given** uma despesa que já foi excluída anteriormente, **When** a cabeleireira tenta consultar seus detalhes, atualizar seus dados ou excluí-la novamente pelo identificador, **Then** o sistema trata o registro como inexistente ou indisponível no escopo da conta autenticada.

---

### User Story 5 - Proteção de Acesso e Isolamento Estrito Entre Cabeleireiras (Priority: P1)

Como cabeleireira e responsável pela gestão financeira do meu salão, quero a garantia absoluta de que apenas solicitações devidamente autenticadas possam operar sobre despesas e de que nenhuma outra profissional consiga listar, filtrar, detalhar, editar ou excluir minhas despesas, nem descobrir se determinado identificador pertence à minha conta.

**Why this priority**: Dados financeiros são altamente sensíveis; exigir credencial válida em todas as operações e manter isolamento estrito entre profissionais são regras invioláveis de segurança e privacidade da plataforma.

**Independent Test**: Pode ser testada de forma independente executando todas as operações sem credencial ou com credencial inválida, adulterada ou expirada, e simulando duas profissionais distintas (Profissional A e Profissional B) tentando listar, filtrar, detalhar, atualizar e excluir despesas uma da outra.

**Acceptance Scenarios**:

1. **Given** qualquer operação de criação, listagem, filtragem, detalhamento, atualização ou exclusão de despesa, **When** uma solicitação é enviada sem credencial de acesso, com formato inválido, com assinatura adulterada ou com prazo expirado, **Then** o sistema bloqueia a operação imediatamente como não autorizada antes de processar qualquer regra de negócio.
2. **Given** despesas cadastradas para a Profissional A e despesas cadastradas para a Profissional B (inclusive com mesmas datas, categorias e descrições), **When** a Profissional A realiza listagens ou aplica filtros de período e categoria, **Then** apenas as despesas da Profissional A são consideradas e exibidas, sem qualquer vazamento de registros da Profissional B.
3. **Given** uma despesa pertencente à Profissional B ou um identificador inexistente, **When** a Profissional A tenta detalhar, atualizar ou excluir esse identificador, **Then** a operação é bloqueada com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais), e os dados da Profissional B permanecem completamente intactos.

---

### Edge Cases

- **Campos obrigatórios ausentes, nulos ou apenas espaços em branco**: tentativas de criar ou atualizar uma despesa sem descrição ou categoria, ou contendo apenas espaços, ou sem valor ou data, devem ser rejeitadas na validação de entrada com mensagens claras e padronizadas.
- **Excesso de tamanho e higienização de espaços**: valores de descrição acima de 255 caracteres ou de categoria acima de 100 caracteres devem ser rejeitados de forma controlada; espaços extras nas extremidades de descrição e categoria devem ser removidos ao persistir.
- **Valores monetários limites e precisão exata**: valor igual a zero (`0,00`), valores negativos, valores com mais de duas casas decimais ou com mais de oito dígitos inteiros devem ser rejeitados sem arredondamentos silenciosos; o menor valor positivo (`0,01`) e o limite superior (`99.999.999,99`) devem ser aceitos preservando precisão exata de centavos.
- **Filtros de período parciais, iguais, invertidos ou malformados**: informar apenas data inicial ou apenas data final deve filtrar corretamente de forma aberta na outra ponta (ambos os limites inclusivos); data inicial igual à data final deve retornar apenas despesas daquele dia exato; data inicial posterior à data final ou datas em formato inválido devem ser rejeitadas com erro claro de validação.
- **Filtro de categoria vazio, apenas espaços ou combinado**: categoria omitida ou composta apenas por espaços deve ser tratada como não informada; comparações de categoria devem ignorar diferenças entre maiúsculas e minúsculas e espaços externos; combinações de período e categoria sem correspondências devem retornar lista vazia.
- **Múltiplas despesas na mesma data**: quando houver mais de uma despesa na mesma data, a ordenação deve manter desempate determinístico pelo maior identificador primeiro.
- **Datas passadas, atuais e futuras**: todas as datas válidas de calendário (passadas, presentes ou futuras) devem ser aceitas para permitir tanto lançamentos retroativos quanto despesas provisionadas do salão.
- **Tentativa de falsificação de proprietária**: qualquer identificador de cabeleireira enviado no corpo ou em parâmetros da solicitação deve ser ignorado, prevalecendo sempre a identidade extraída da credencial autenticada.
- **Acesso cruzado, identificador inexistente ou despesa já excluída**: solicitações de detalhamento, atualização ou exclusão para um identificador inexistente, já removido ou pertencente a outra cabeleireira devem produzir resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada.
- **Despesas idênticas entre contas ou na mesma conta**: duas cabeleireiras distintas podem registrar despesas com mesma descrição, valor, data e categoria de forma totalmente independente; dentro da mesma conta, lançamentos idênticos (por exemplo, compras repetidas no mesmo dia) não devem gerar conflito inesperado.
- **Corpo de solicitação malformado ou tipos incompatíveis**: cargas ilegíveis ou com formatos incompatíveis para valor monetário ou data devem ser tratadas de forma padronizada como erro de entrada do solicitante, sem vazar detalhes internos do servidor.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE permitir que uma cabeleireira autenticada registre uma nova despesa operacional informando os campos obrigatórios (`descrição`, `valor`, `data` e `categoria`), retornando os dados estruturados da despesa criada com seu identificador único.
- **FR-002**: O sistema DEVE vincular automaticamente toda nova despesa exclusivamente à cabeleireira autenticada obtida a partir do contexto centralizado de identidade do domínio de Acesso/Conta, ignorando qualquer identificador de profissional eventualmente enviado nos dados ou parâmetros da solicitação.
- **FR-003**: O sistema DEVE validar os dados de entrada no registro e na atualização de despesas, exigindo `descrição` não vazia (até 255 caracteres), `valor` obrigatório estritamente positivo com precisão monetária exata (de `0,01` até `99.999.999,99`, até 8 dígitos inteiros e 2 casas decimais, sem arredondamentos silenciosos), `data` obrigatória como data de calendário válida sem componente horário e `categoria` não vazia (até 100 caracteres), rejeitando entradas inválidas com mensagens claras e padronizadas.
- **FR-004**: O sistema DEVE permitir que a cabeleireira autenticada liste exclusivamente suas próprias despesas ordenadas pela `data` de forma decrescente (da mais recente para a mais antiga), com desempate determinístico pelo maior identificador primeiro para despesas na mesma data.
- **FR-005**: O sistema DEVE oferecer filtros opcionais na listagem por período (`data inicial` e/ou `data final`, com limites inclusivos, aplicáveis isoladamente ou em conjunto) e por `categoria` (correspondência sem distinção entre maiúsculas e minúsculas e desconsiderando espaços externos), combináveis entre si e restritos estritamente às despesas da cabeleireira autenticada, retornando lista vazia quando não houver correspondências.
- **FR-006**: O sistema DEVE validar a consistência dos filtros de período na listagem, rejeitando solicitações em que a `data inicial` seja posterior à `data final` ou que contenham datas malformadas com erro claro e padronizado de validação, sem gerar falhas internas inesperadas.
- **FR-007**: O sistema DEVE permitir que a cabeleireira autenticada consulte os dados completos de uma despesa específica pelo identificador, exclusivamente quando essa despesa pertencer ao seu domínio.
- **FR-008**: O sistema DEVE permitir que a cabeleireira autenticada atualize os dados (`descrição`, `valor`, `data` e `categoria`) de uma despesa pertencente ao seu domínio, aplicando integralmente as regras de validação de entrada e preservando a propriedade original da conta.
- **FR-009**: O sistema DEVE permitir que a cabeleireira autenticada exclua definitivamente uma despesa pertencente ao seu domínio, removendo-a das consultas subsequentes e impedindo que ela continue compondo o abatimento de custos em futuros fechamentos financeiros do período.
- **FR-010**: O sistema DEVE exigir credencial autenticada válida em todas as operações de despesas, bloqueando imediatamente solicitações sem credencial, com credencial inválida, adulterada ou expirada antes da execução de qualquer regra de negócio.
- **FR-011**: O sistema DEVE aplicar isolamento estrito de domínio em todas as operações de leitura e escrita de despesas (listagem, filtragem, detalhamento, registro, atualização e exclusão), filtrando explicitamente cada operação pela identificação da cabeleireira proprietária.
- **FR-012**: O sistema DEVE bloquear tentativas de detalhar, atualizar ou excluir um identificador inexistente, já excluído ou pertencente a outra cabeleireira com resposta uniforme de recurso inexistente ou indisponível no escopo da conta autenticada (prevenindo enumeração de registros de outras profissionais, em consonância com o padrão estabelecido em `[S2-01]`), mantendo os registros de outras profissionais inalterados.
- **FR-013**: O sistema DEVE utilizar exclusivamente estruturas dedicadas de entrada e saída desacopladas das entidades internas de persistência em todas as operações de despesas, sem nunca expor diretamente entidades de persistência ou dados sensíveis da conta.
- **FR-014**: O sistema DEVE tratar de forma global e padronizada todos os fluxos de erro previstos (falhas de validação, filtros inconsistentes, credenciais ausentes ou inválidas, carga malformada e recursos não encontrados/indisponíveis), sem expor rastreamentos internos e sem produzir falhas internas inesperadas do servidor.
- **FR-015**: O domínio Financeiro DEVE reutilizar diretamente os mecanismos centralizados de resolução da cabeleireira autenticada e de verificação de propriedade fornecidos pelo domínio de Acesso/Conta, preservando integralmente a organização modular existente nos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro) e mantendo todos os artefatos de gestão de despesas encapsulados dentro do domínio Financeiro.
- **FR-016**: A entrega DEVE incluir cobertura automatizada espelhando a estrutura do domínio Financeiro (cobrindo registro, listagem sem filtros e com filtros de período e categoria, ordenação decrescente por data, detalhamento, atualização, exclusão, validação de entrada e de filtros, exigência de credencial válida e isolamento estrito entre cabeleireiras) e atualização da coleção versionada de verificação manual do projeto com uma seção dedicada a despesas do domínio Financeiro cobrindo todo o ciclo de cadastro, consulta com e sem filtros, detalhamento, atualização, exclusão, entrada inválida e identificador inexistente, utilizando variáveis de ambiente sem credenciais fixas.

### Key Entities

- **Despesa** (domínio Financeiro): Representa um custo operacional lançado para o salão sob responsabilidade exclusiva de uma cabeleireira. Atributos essenciais: identificador único, referência obrigatória à `Usuária` proprietária, `descrição` (obrigatória, até 255 caracteres), `valor` (obrigatório, valor monetário exato estritamente positivo com precisão de centavos), `data` (obrigatória, data de calendário sem componente horário) e `categoria` (obrigatória no cadastro e atualização, texto estruturado até 100 caracteres).
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Conta profissional autenticada resolvida exclusivamente a partir do contexto de segurança da solicitação, definindo a fronteira estrita de propriedade das despesas.
- **Fechamento Financeiro do Período** (domínio Financeiro, consumidor futuro `[S4-04]`): Apuração consolidada futura que somará o faturamento dos atendimentos concluídos e abaterá o total das despesas do mesmo período para determinar o saldo líquido do salão.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos fluxos de registro, listagem, filtragem, detalhamento, atualização e exclusão de despesas funcionam de ponta a ponta para uma cabeleireira autenticada operando exclusivamente sobre suas próprias despesas, mantendo precisão monetária exata de centavos em todas as operações.
- **SC-002**: 100% das solicitações com dados inválidos (campos obrigatórios ausentes ou em branco, limites de tamanho excedidos, valor zero, negativo ou com precisão inválida, datas malformadas) ou com filtros de período inconsistentes (`data inicial` posterior à `data final`) recebem respostas claras e padronizadas de erro de validação, com 0 falhas internas inesperadas do servidor.
- **SC-003**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das tentativas de acesso cruzado (listagem, filtragem, detalhamento, atualização e exclusão de despesas de outra profissional) são bloqueadas com 0 vazamentos de dados, 0 indícios de existência de registros alheios e 0 alterações indevidas em dados de terceiros.
- **SC-004**: 100% das consultas sem filtros, com filtro de período, com filtro de categoria e com filtros combinados retornam exatamente o subconjunto correspondente ordenado pela data decrescente em menos de 1 segundo para um histórico típico de salão (até 2.000 despesas por profissional).
- **SC-005**: 100% das operações de despesas enviadas sem credencial válida são bloqueadas antes de alcançar qualquer regra de negócio.
- **SC-006**: 100% dos artefatos permanecem encapsulados no domínio Financeiro preservando a separação modular dos cinco domínios do sistema, e 100% dos cenários adicionados à coleção versionada de verificação manual operam sem credenciais fixas.

## Assumptions

- Esta especificação apoia-se integralmente na modelagem de domínio entregue em `001-entidades-dominio` e nos mecanismos de autenticação sem estado, resolução centralizada da profissional autenticada e política anti-enumeração estabelecidos no card `[S2-01]`.
- O campo `categoria` é tratado como texto livre estruturado de até 100 caracteres (alinhado à modelagem existente de `Despesa` e ao padrão adotado no card `[S2-03]` para categorias do catálogo), obrigatório no cadastro e na atualização conforme escopo funcional, com remoção de espaços externos ao persistir e comparação insensível a maiúsculas e minúsculas na filtragem, sem restringir a uma lista fixa fechada.
- A exclusão de uma despesa realiza remoção definitiva (ao contrário de clientes e serviços, que adotam inativação lógica), pois não existem registros históricos dependentes de uma despesa e lançamentos excluídos por engano não devem impactar futuros fechamentos financeiros do período (`[S4-04]`).
- Qualquer data de calendário válida (passada, atual ou futura) é aceita no registro e na atualização de despesas, atendendo tanto lançamentos retroativos quanto custos provisionados ou agendados do salão.
- A listagem padrão retorna todas as despesas da cabeleireira autenticada compatíveis com os filtros informados ordenadas pela data da mais recente para a mais antiga (com desempate determinístico pelo maior identificador primeiro), volume adequado à rotina de um salão no MVP sem exigir paginação complexa nesta entrega.
- Despesas com descrição, valor, data e categoria idênticos são permitidas entre contas de cabeleireiras distintas (independência total entre domínios) e também dentro da mesma conta (por exemplo, compras idênticas realizadas no mesmo dia).
- A definição exata de rotas, nomenclatura de parâmetros e campos de saída, estratégia de consulta e estrutura dos cenários na coleção versionada de verificação manual será detalhada na fase de planejamento técnico (`/speckit.plan`).
