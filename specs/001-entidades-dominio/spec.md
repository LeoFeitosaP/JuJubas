# Feature Specification: Entidades de Domínio do Software da Juju

**Feature Branch**: `feature/funcoes-iniciais`
**Created**: 2026-12-11
**Status**: Draft
**Input**: User description: "Implementar as entidades de domínio do projeto Software da Juju seguindo estritamente a especificação SDD (cards [S1-03], [S1-04] e [S1-05]) e o esquema inicial de dados já definido, cobrindo os módulos de acesso, clientes, catálogo, agenda e financeiro."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Estruturação de Conta da Profissional e Isolamento de Dados (Priority: P1)

Como profissional usuária do Software da Juju, quero que minha conta de acesso seja modelada como a âncora única de propriedade de todos os dados do meu salão, garantindo que clientes, serviços, atendimentos e despesas pertençam exclusivamente a uma única conta sem risco de mistura entre profissionais.

**Why this priority**: O isolamento por conta (`Usuária`) é um princípio inviolável do produto e pré-requisito estrutural para todos os demais módulos de negócio (clientes, catálogo, agenda e financeiro).

**Independent Test**: Pode ser testada de forma independente validando que uma conta possui identificador único gerado automaticamente, nome, e-mail único, representação protegida de senha e carimbo de data/hora de criação obrigatórios, e que tentativas de duplicar e-mail ou criar registros raiz sem conta vinculada são impedidas.

**Acceptance Scenarios**:

1. **Given** os dados obrigatórios de uma nova profissional (nome, e-mail inédito, representação protegida de senha e data/hora de criação), **When** o modelo de conta é validado para persistência, **Then** a conta `Usuária` é aceita com identificador único atribuído automaticamente e todos os atributos obrigatórios íntegros.
2. **Given** uma conta `Usuária` já registrada com um determinado endereço de e-mail, **When** tenta-se registrar outra conta utilizando o mesmo e-mail, **Then** o modelo rejeita a duplicidade garantindo unicidade de identificação por e-mail.

---

### User Story 2 - Cadastro de Clientes e Catálogo de Serviços com Recorrência (Priority: P1)

Como profissional do salão, quero que os registros de clientes (incluindo dados de contato, aniversário opcional e observações gerais) e as variações de serviços do catálogo (com categoria, preço padrão exato e intervalo opcional de retorno em dias) estejam estruturados e vinculados à minha conta para suportar agendamentos, lembretes de retorno e felicitações de aniversário.

**Why this priority**: Clientes e serviços formam a base operacional imediata da agenda e do CRM do salão; sem essa modelagem, não é possível registrar atendimentos nem campanhas de recorrência.

**Independent Test**: Pode ser testada de forma independente verificando a criação estrutural de registros de `Cliente` (com e sem data de nascimento e observações) e de `Serviço` (com e sem dias de recorrência), exigindo obrigatoriamente a associação à conta `Usuária` proprietária e precisão exata de duas casas decimais no preço padrão.

**Acceptance Scenarios**:

1. **Given** uma conta `Usuária` existente e dados mínimos de cliente (nome e telefone), **When** um registro de `Cliente` é validado omitindo data de nascimento e observações gerais, **Then** o registro é aceito normalmente como pertencente àquela conta, preservando os campos opcionais como ausentes sem erro.
2. **Given** uma conta `Usuária` existente e uma variação de serviço com categoria, nome da variação e preço padrão com duas casas decimais, **When** o registro de `Serviço` é validado informando um intervalo inteiro de dias para recorrência (ou omitindo-o), **Then** o serviço é aceito com precisão monetária exata e vínculo obrigatório à conta proprietária.
3. **Given** uma tentativa de registrar um `Cliente` ou um `Serviço` sem referência a uma `Usuária` proprietária, **When** a integridade estrutural do registro é verificada, **Then** o registro é rejeitado por violar a obrigatoriedade de isolamento por conta.

---

### User Story 3 - Registro de Atendimentos, Itens Praticados e Ficha Técnica (Priority: P2)

Como profissional do salão, quero registrar atendimentos vinculados a uma cliente com data/hora, status de ciclo de vida controlado, valor total, anotações técnicas (ficha técnica) e os itens de serviço executados com seus preços praticados no momento do atendimento, preservando o histórico financeiro mesmo que os preços do catálogo mudem no futuro.

**Why this priority**: O atendimento com itens praticados e ficha técnica materializa o núcleo operacional do salão e protege a integridade histórica do faturamento antes da construção dos fluxos de interface e cálculo financeiro.

**Independent Test**: Pode ser testada de forma independente validando a estrutura de `Atendimento` com seus três estados válidos (`AGENDADO`, `CONCLUIDO`, `CANCELADO`), associação obrigatória a `Usuária` e `Cliente`, composição com `Item de Atendimento` vinculado a `Serviço`, preservação do preço praticado independente do preço atual do catálogo e remoção automática de itens órfãos.

**Acceptance Scenarios**:

1. **Given** uma `Usuária`, uma `Cliente` e um ou mais `Serviço` válidos, **When** um `Atendimento` é modelado com data/hora, status `AGENDADO`, valor total exato, anotações técnicas opcionais e itens contendo o preço praticado no momento, **Then** todos os dados e vínculos são preservados de forma íntegra e o ciclo de vida dos itens permanece atrelado ao atendimento.
2. **Given** um `Atendimento` já registrado com um `Item de Atendimento` cujo preço praticado foi copiado na ocasião, **When** o preço padrão do `Serviço` correspondente no catálogo é alterado posteriormente, **Then** o preço praticado armazenado no item histórico permanece inalterado.
3. **Given** um `Atendimento` composto por múltiplos itens, **When** um item é removido da lista do atendimento ou o atendimento é excluído, **Then** nenhum registro de `Item de Atendimento` órfão permanece no modelo.

---

### User Story 4 - Registro de Despesas Operacionais do Salão (Priority: P3)

Como profissional do salão, quero registrar despesas operacionais associadas à minha conta contendo descrição, valor monetário exato, data de calendário e categoria opcional para viabilizar futuramente a apuração do saldo líquido na regra financeira 60/40.

**Why this priority**: A modelagem de `Despesa` completa o mapa de dados do MVP na camada financeira sem bloquear a agenda ou o cadastro básico de clientes e serviços.

**Independent Test**: Pode ser testada de forma independente validando a criação de registros de `Despesa` com descrição, valor decimal exato e data de calendário obrigatórios, categoria opcional e vínculo obrigatório com a conta `Usuária` proprietária.

**Acceptance Scenarios**:

1. **Given** uma conta `Usuária` válida e os dados obrigatórios de uma despesa (descrição, valor com duas casas decimais e data de calendário), **When** a despesa é validada com ou sem categoria informada, **Then** o registro é aceito com precisão monetária exata e vínculo exclusivo à conta proprietária.
2. **Given** uma tentativa de registrar uma `Despesa` sem conta `Usuária` vinculada ou sem valor monetário, **When** a integridade do registro é verificada, **Then** o registro é rejeitado por ausência de dado obrigatório.

---

### Edge Cases

- **Duplicidade de e-mail entre contas**: duas contas de `Usuária` tentando usar o mesmo endereço de e-mail devem ser barradas pela restrição de unicidade.
- **Campos opcionais omitidos**: registros com `data de nascimento`, `observações gerais`, `dias de recorrência`, `anotações técnicas` ou `categoria` de despesa nulos/ausentes não devem causar falhas de validação ou perda de integridade.
- **Valores inválidos de status de atendimento**: qualquer status fora do conjunto fechado (`AGENDADO`, `CONCLUIDO`, `CANCELADO`) deve ser rejeitado.
- **Alteração posterior de preço no catálogo**: atualizar o preço padrão de um `Serviço` não pode alterar retroativamente o preço praticado nos registros de `Item de Atendimento` anteriores.
- **Remoção de item ou atendimento pai**: excluir um item da coleção do atendimento ou remover o atendimento pai não deve deixar registros órfãos de `Item de Atendimento`.
- **Limites de precisão monetária**: valores monetários de até 10 dígitos totais com exatamente 2 casas decimais devem ser mantidos sem erros de arredondamento de ponto flutuante.
- **Divergência entre modelo de domínio e esquema inicial de dados**: qualquer discrepância de nomes, tipos, nulabilidade ou restrições entre as entidades especificadas e o esquema inicial persistido deve ser detectada imediatamente na verificação de inicialização do sistema.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE modelar a entidade `Usuária` contendo identificador único gerado automaticamente, nome completo obrigatório, e-mail obrigatório e único, representação protegida de senha obrigatória e data/hora de criação obrigatória.
- **FR-002**: O sistema DEVE garantir o isolamento estrito por conta exigindo que todas as entidades raiz de negócio (`Cliente`, `Serviço`, `Atendimento` e `Despesa`) possuam vínculo obrigatório com uma única `Usuária` proprietária.
- **FR-003**: O sistema DEVE modelar a entidade `Cliente` contendo identificador único gerado automaticamente, `Usuária` proprietária obrigatória, nome obrigatório, telefone obrigatório, data de nascimento opcional (representada como data de calendário sem horário) e observações gerais opcionais em texto livre.
- **FR-004**: O sistema DEVE modelar a entidade `Serviço` contendo identificador único gerado automaticamente, `Usuária` proprietária obrigatória, categoria obrigatória, nome da variação obrigatório, preço padrão obrigatório com precisão monetária decimal exata (até 10 dígitos totais e 2 casas decimais) e intervalo de recorrência opcional expresso em quantidade inteira de dias.
- **FR-005**: O sistema DEVE restringir o status do ciclo de vida de um atendimento exclusivamente aos três estados definidos no domínio: `AGENDADO`, `CONCLUIDO` e `CANCELADO`.
- **FR-006**: O sistema DEVE modelar a entidade `Atendimento` contendo identificador único gerado automaticamente, `Usuária` proprietária obrigatória, `Cliente` atendida obrigatória, data e hora obrigatórias, status obrigatório conforme os valores permitidos, valor total obrigatório com precisão monetária decimal exata (até 10 dígitos totais e 2 casas decimais), anotações técnicas opcionais em texto livre e coleção associada de itens de atendimento.
- **FR-007**: O sistema DEVE modelar a entidade `Item de Atendimento` contendo identificador único gerado automaticamente, `Atendimento` pai obrigatório, `Serviço` referenciado obrigatório e preço praticado obrigatório com precisão monetária decimal exata (até 10 dígitos totais e 2 casas decimais).
- **FR-008**: O sistema DEVE preservar o histórico financeiro dos atendimentos armazenando o preço praticado diretamente em cada `Item de Atendimento`, mantendo-o independente de alterações futuras no preço padrão do `Serviço` no catálogo.
- **FR-009**: O sistema DEVE gerenciar o ciclo de vida dos registros de `Item de Atendimento` de forma composta ao `Atendimento` pai, assegurando propagação de alterações e remoção automática de itens órfãos quando desvinculados ou quando o atendimento for excluído.
- **FR-010**: O sistema DEVE modelar a entidade `Despesa` contendo identificador único gerado automaticamente, `Usuária` proprietária obrigatória, descrição obrigatória, valor obrigatório com precisão monetária decimal exata (até 10 dígitos totais e 2 casas decimais), data de calendário obrigatória (sem componente horário) e categoria opcional.
- **FR-011**: O sistema DEVE organizar as entidades e conceitos de domínio respeitando os cinco domínios funcionais definidos na constituição do projeto: Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro.
- **FR-012**: O sistema DEVE recuperar sob demanda as associações pai-filho ao consultar registros dependentes, evitando o carregamento automático desnecessário de registros pais quando apenas os dados do registro filho são acessados.
- **FR-013**: O sistema DEVE representar todos os valores monetários com aritmética decimal exata (2 casas decimais e até 10 dígitos totais) e distinguir claramente datas de calendário (sem hora) de registros completos de data e hora.
- **FR-014**: O sistema DEVE validar automaticamente na inicialização a compatibilidade estrutural integral entre as entidades de domínio especificadas e o esquema inicial de dados definido, interrompendo a inicialização em caso de divergência.
- **FR-015**: Esta especificação DEVE limitar seu escopo exclusivamente às entidades de domínio, à enumeração de status de atendimento e à configuração de validação estrutural na inicialização, mantendo interfaces de interação, fluxos de serviço e consultas personalizadas fora deste entregável.

### Key Entities

- **Usuária** (domínio de Acesso/Conta): Representa a conta da cabeleireira proprietária dos dados do salão. Atributos: identificador único, nome (obrigatório), e-mail (obrigatório e único), senha protegida (obrigatória) e data/hora de criação (obrigatória). Relaciona-se como proprietária de clientes, serviços, atendimentos e despesas.
- **Cliente** (domínio de Clientes): Representa uma cliente atendida no salão. Atributos: identificador único, referência obrigatória à `Usuária` proprietária, nome (obrigatório), telefone (obrigatório), data de nascimento (opcional, apenas data) e observações gerais (opcional, texto longo).
- **Serviço** (domínio de Catálogo): Representa um serviço e sua variação oferecidos pelo salão. Atributos: identificador único, referência obrigatória à `Usuária` proprietária, categoria (obrigatória), nome da variação (obrigatório), preço padrão (obrigatório, monetário com 2 casas decimais) e dias de recorrência (opcional, número inteiro).
- **Status de Atendimento** (domínio de Agenda): Enumeração fechada de estados válidos do ciclo de vida de um atendimento: `AGENDADO`, `CONCLUIDO` e `CANCELADO`.
- **Atendimento** (domínio de Agenda): Representa um agendamento ou atendimento realizado com ficha técnica. Atributos: identificador único, referência obrigatória à `Usuária` proprietária, referência obrigatória à `Cliente`, data e hora (obrigatória), status (obrigatório, dentre os estados válidos), valor total (obrigatório, monetário com 2 casas decimais), anotações técnicas (opcional, texto longo) e coleção de itens de atendimento associados.
- **Item de Atendimento** (domínio de Agenda): Representa cada serviço executado dentro de um atendimento específico, congelando seu valor histórico. Atributos: identificador único, referência obrigatória ao `Atendimento` pai, referência obrigatória ao `Serviço` executado e preço praticado (obrigatório, monetário com 2 casas decimais).
- **Despesa** (domínio Financeiro): Representa uma despesa operacional registrada pelo salão. Atributos: identificador único, referência obrigatória à `Usuária` proprietária, descrição (obrigatória), valor (obrigatório, monetário com 2 casas decimais), data de ocorrência (obrigatória, apenas data) e categoria (opcional).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das 6 entidades de domínio e dos 3 estados de atendimento previstos nos cards `[S1-03]`, `[S1-04]` e `[S1-05]` estão especificados e modelados com todos os seus atributos, regras de obrigatoriedade e relacionamentos de propriedade.
- **SC-002**: 100% das verificações de compatibilidade estrutural entre as entidades de domínio e o esquema inicial de dados são aprovadas durante a inicialização do sistema, com zero estruturas ausentes, nomes divergentes ou tipos de valor incompatíveis.
- **SC-003**: 100% dos atributos monetários preservam exatamente 2 casas decimais (com capacidade de até 10 dígitos totais) sem ocorrência de erros de arredondamento em ciclos de leitura e gravação.
- **SC-004**: 100% das entidades raiz do salão (`Cliente`, `Serviço`, `Atendimento` e `Despesa`) exigem vinculação explícita a uma única `Usuária` proprietária, resultando em zero registros órfãos de conta.
- **SC-005**: Consultas diretas a entidades dependentes recuperam apenas os dados da própria entidade por padrão, sem disparar carregamento automático dos registros pais relacionados enquanto não forem explicitamente acessados.
- **SC-006**: 0 interfaces de exposição externa, regras operacionais de negócio ou camadas de consulta personalizada são introduzidas neste entregável, mantendo aderência estrita ao recorte definido.

## Assumptions

- O escopo desta entrega restringe-se aos cards SDD `[S1-03]`, `[S1-04]` e `[S1-05]`; interfaces de atendimento a requisições, cálculos operacionais (como regra 60/40, listagem de aniversariantes, alertas de retorno e autenticação) e camadas de consulta pertencem a entregas subsequentes.
- Seguindo a Constituição do projeto (Seção 5, que exige tratar valores nulos na filtragem de aniversariantes sem erro) e os requisitos desta solicitação, `data de nascimento` em `Cliente` e `dias de recorrência` em `Serviço` são considerados opcionais no domínio; eventuais restrições conflitantes no rascunho do esquema inicial deverão estar alinhadas antes da validação automática em tempo de execução.
- Assume-se o esquema inicial de dados já definido como referência estrutural para nomes de estruturas, colunas e relacionamentos, sujeito à correção prévia de eventuais falhas sintáticas ou de localização encontradas no arquivo de definição inicial antes da execução da validação de inicialização.
- Regras de integridade referencial de exclusão em cascata definidas no esquema inicial permanecem governadas pela definição versionada do esquema de dados.
- Valores iniciais padrão (como data/hora de criação da conta, status inicial `AGENDADO` e valor total inicial `0.00`) seguem as convenções já estabelecidas no esquema inicial de dados.
