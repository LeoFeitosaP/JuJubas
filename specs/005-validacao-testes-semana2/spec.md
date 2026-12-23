# Feature Specification: Validação e Bateria de Testes dos Fluxos da Semana 2

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-15  
**Status**: Draft  
**Input**: User description: "Implementar o card [S2-04] — Validação e Bateria de Testes dos Endpoints da Semana 2 (Auth, Clientes e Catálogo de Serviços) via documentação interativa, coleção de testes e bateria automatizada no backend do projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Validação Automatizada Ponta a Ponta dos Fluxos da Semana 2 e Isolamento de Domínio (Priority: P1)

Como responsável pela qualidade e segurança do Software da Juju, quero executar uma bateria automatizada e reproduzível de testes integrados cobrindo de ponta a ponta os fluxos de Acesso/Conta, Clientes e Catálogo de Serviços, para comprovar que autenticação, operações de cadastro, listagem, busca, atualização, inativação e isolamento estrito entre cabeleireiras funcionam de maneira confiável e sem vazamento de dados.

**Why this priority**: A validação automatizada ponta a ponta garante que todo o núcleo entregue na Semana 2 opere de forma integrada e segura antes de avançar para os módulos de Agenda e Financeiro, evitando regressões silenciosas.

**Independent Test**: Pode ser testada de forma independente executando a suíte automatizada de ponta a ponta contra o sistema completo, verificando fluxos felizes sequenciais, cenários de erro obrigatórios, conformidade dos contratos de resposta e isolamento estrito entre duas profissionais distintas.

**Acceptance Scenarios**:

1. **Given** uma conta profissional ativa previamente cadastrada ou provisionada, **When** a bateria automatizada executa o fluxo feliz completo (autenticação, consulta do próprio perfil, criação/listagem/busca/detalhamento/atualização/inativação de clientes e criação/listagem/filtragem por categoria/busca/detalhamento/atualização/inativação de serviços), **Then** todas as operações são concluídas com êxito, persistindo os dados corretamente e retornando apenas os contratos públicos padronizados sem expor estruturas internas de armazenamento ou rastreamentos técnicos.
2. **Given** solicitações enviadas sem credencial de acesso, com credencial malformada, com assinatura inválida ou com prazo de validade expirado, **When** a bateria automatizada tenta acessar o perfil autenticado ou qualquer operação de Clientes ou Catálogo de Serviços, **Then** todas as tentativas são rejeitadas imediatamente como não autorizadas ou proibidas antes de processar qualquer regra de negócio.
3. **Given** solicitações com dados inválidos (campos obrigatórios ausentes ou em branco, formatos inválidos, limites excedidos, valores negativos ou incompatíveis) ou referenciando identificadores inexistentes ou já inativados, **When** a bateria automatizada submete essas operações em Acesso/Conta, Clientes e Catálogo de Serviços, **Then** o sistema retorna respostas padronizadas de erro de validação ou de recurso indisponível/inexistente, mantendo os dados íntegros e sem gerar nenhuma falha interna inesperada do servidor.
4. **Given** duas profissionais autenticadas de forma independente (Profissional A e Profissional B), cada uma com seus próprios clientes e serviços cadastrados, **When** a Profissional A tenta listar, buscar, filtrar, detalhar, atualizar ou inativar registros pertencentes à Profissional B, **Then** a listagem exibe apenas os registros da Profissional A e todas as operações diretas por identificador sobre registros da Profissional B são bloqueadas de maneira uniforme sem vazar existência ou alterar dados alheios.

---

### User Story 2 - Revisão e Consolidação do Tratamento Global de Erros Sem Falhas Internas (Priority: P1)

Como usuária e mantenedora do sistema, quero que qualquer condição anormal identificada durante a bateria de testes (como carga malformada, tipo de parâmetro incompatível, parâmetro obrigatório ausente, método ou formato não suportado, rota inexistente ou conflito de integridade) seja interceptada de forma centralizada e convertida em uma resposta de erro clara e semântica, eliminando completamente falhas internas inesperadas do servidor.

**Why this priority**: Respostas inesperadas de erro interno quebram a experiência da aplicação cliente, dificultam diagnósticos e podem expor detalhes internos sensíveis do sistema.

**Independent Test**: Pode ser testada de forma independente submetendo solicitações deliberadamente defeituosas ou incompatíveis para cada categoria de erro prevista e verificando que todas retornam o código semântico apropriado e o mesmo formato padronizado de erro, sem rastreamentos internos nem erros internos do servidor.

**Acceptance Scenarios**:

1. **Given** uma solicitação com corpo ilegível, malformado ou com campos em formato incompatível com o esperado (como texto no lugar de valor numérico ou data inválida), **When** o sistema processa a requisição, **Then** a falha é convertida em resposta padronizada de entrada inválida indicando o problema de forma segura, sem retornar falha interna do servidor.
2. **Given** uma solicitação com tipo de parâmetro incompatível no caminho ou na consulta (por exemplo, um identificador não numérico), parâmetro obrigatório ausente, tipo de conteúdo não suportado, ação não permitida para o recurso ou caminho inexistente, **When** o tratamento global de erros intercepta a ocorrência, **Then** o sistema responde com a categoria semântica adequada (entrada inválida, recurso não encontrado, método/formato não suportado ou acesso negado) no formato padronizado de erro.
3. **Given** uma violação de integridade de dados ou tentativa de acesso a recurso inexistente ou indisponível no escopo da conta, **When** o fluxo falha durante o processamento, **Then** o tratamento global retorna o erro semântico correspondente (conflito de integridade ou recurso não encontrado) sem expor mensagens brutas de armazenamento nem rastreamentos internos.

---

### User Story 3 - Documentação Interativa com Autenticação Portadora para Exploração e Teste (Priority: P2)

Como desenvolvedora ou integrante da equipe validando o produto, quero acessar uma documentação interativa completa dos recursos de Acesso/Conta, Clientes e Catálogo de Serviços, com suporte a autenticação portadora diretamente na interface, para inspecionar contratos e testar operações ponta a ponta de maneira visual mantendo a proteção estrita de todas as rotas de negócio.

**Why this priority**: A documentação interativa acelera o alinhamento entre quem valida o servidor e quem consome os recursos na aplicação cliente, permitindo testar fluxos autenticados sem ferramentas externas complexas.

**Independent Test**: Pode ser testada de forma independente abrindo a interface de documentação em ambiente com exposição habilitada, autenticando-se via operação de entrada com credenciais válidas, aplicando a credencial emitida no mecanismo de autorização da interface e executando operações de Clientes e Catálogo de Serviços, além de confirmar que a desativação por configuração bloqueia a página sem afetar rotas de negócio.

**Acceptance Scenarios**:

1. **Given** o ambiente configurado para expor a documentação interativa, **When** a pessoa acessa a documentação sem estar autenticada, **Then** consegue visualizar a lista de operações, parâmetros, modelos de entrada/saída e respostas de erro de Acesso/Conta, Clientes e Catálogo de Serviços, enquanto qualquer tentativa de executar uma operação protegida de negócio sem credencial continua bloqueada.
2. **Given** uma credencial portadora obtida na operação de autenticação da própria documentação interativa, **When** a pessoa informa essa credencial no mecanismo de autorização da interface e executa operações de perfil, Clientes e Catálogo de Serviços, **Then** a credencial é enviada automaticamente nas solicitações subsequentes e todas as operações autenticadas funcionam de ponta a ponta.
3. **Given** um ambiente configurado com a exposição pública da documentação desabilitada (como em produção), **When** alguém tenta acessar as rotas da documentação ou da especificação dos contratos sem credencial válida, **Then** o acesso é bloqueado pela camada de segurança sem relaxar a proteção de nenhum recurso de negócio.

---

### User Story 4 - Coleção Versionada e Parametrizada de Cenários de Validação (Priority: P2)

Como pessoa validando os fluxos do sistema manualmente ou em execução sequencial automatizável, quero dispor de uma coleção de requisições versionada no repositório e integralmente parametrizada por variáveis de ambiente, cobrindo Acesso/Conta, Clientes, Catálogo de Serviços e isolamento entre duas cabeleireiras sem nenhum segredo ou credencial fixa, para reproduzir toda a bateria de validação da Semana 2 com agilidade e segurança.

**Why this priority**: Uma coleção versionada e parametrizada garante repetibilidade nas validações manuais e exploratórias em qualquer ambiente sem risco de vazar senhas reais ou endereços produtivos no repositório.

**Independent Test**: Pode ser testada de forma independente importando a coleção e o modelo de ambiente em uma ferramenta compatível de execução de requisições, preenchendo apenas as variáveis externas do ambiente local (endereço base e credenciais de teste de duas profissionais) e executando toda a sequência de cenários positivos, negativos e de isolamento cruzado.

**Acceptance Scenarios**:

1. **Given** a coleção versionada e o arquivo modelo de variáveis de ambiente sem credenciais reais ou endereços produtivos fixos, **When** a pessoa configura as variáveis externas do ambiente (como endereço base e credenciais das Profissionais A e B) e executa o fluxo de Acesso/Conta, **Then** o login válido captura e propaga automaticamente a credencial portadora para as requisições seguintes, enquanto credenciais inválidas e acessos sem credencial ou com credencial inválida retornam rejeição de autenticação esperada.
2. **Given** a credencial da Profissional A ativa nas variáveis da coleção, **When** os blocos de Clientes e Catálogo de Serviços são executados sequencialmente, **Then** a coleção valida criação, listagem, busca por nome/telefone, filtragem opcional por categoria, detalhamento, atualização e inativação utilizando identificadores capturados dinamicamente, além de verificar rejeições esperadas para dados inválidos e identificadores inexistentes.
3. **Given** as variáveis de credencial da Profissional A e da Profissional B preenchidas no ambiente da coleção, **When** o bloco de isolamento de domínio é executado, **Then** comprova-se que a Profissional A não lista, não detalha, não edita e não inativa clientes ou serviços pertencentes à Profissional B, recebendo resposta uniforme de indisponibilidade/não encontrado.

---

### Edge Cases

- **Parâmetros de rota ou filtro com tipo incompatível**: enviar texto não numérico onde se espera um identificador numérico (por exemplo, em detalhamento, atualização ou inativação de cliente ou serviço) deve resultar em erro semântico de entrada inválida, nunca em falha interna do servidor.
- **Corpo ausente, vazio ou malformado**: enviar solicitação de criação, atualização ou autenticação sem corpo ou com estrutura sintaticamente inválida deve retornar resposta padronizada de entrada inválida.
- **Método ou formato não suportado e rota desconhecida**: chamar uma operação com verbo não suportado, formato de conteúdo incompatível ou caminho inexistente deve retornar código de erro semântico padronizado, nunca falha interna do servidor.
- **Credencial expirada, adulterada, malformada ou de conta removida**: todas as variações de credencial inválida devem ser interceptadas na camada de segurança antes das regras de negócio, retornando resposta uniforme de acesso não autorizado sem provocar erro interno.
- **Operação sobre registro já inativado ou pertencente a outra cabeleireira**: tentar consultar, atualizar ou inativar cliente ou serviço já inativado ou de outra profissional deve retornar resposta uniforme de recurso não encontrado/indisponível, sem revelar a existência do registro alheio.
- **Tentativa de falsificação de propriedade no corpo da requisição**: enviar identificador de outra cabeleireira ao criar ou editar cliente ou serviço deve ser ignorado, mantendo o vínculo exclusivo à conta autenticada.
- **Exposição indevida de documentação em ambiente restrito**: quando a chave de configuração que libera a documentação interativa estiver desativada, nenhum endereço da documentação pode permanecer acessível publicamente e nenhuma rota de negócio pode perder autenticação em qualquer perfil.
- **Higiene de segredos nos artefatos versionados**: nem a coleção de testes, nem o modelo de ambiente, nem os testes automatizados podem conter senhas reais, chaves de assinatura produtivas ou endereços/credenciais de banco de produção.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar documentação interativa consolidando todas as operações dos domínios de Acesso/Conta, Clientes e Catálogo de Serviços, descrevendo parâmetros, estruturas de entrada, estruturas de saída e respostas de erro previstas.
- **FR-002**: A documentação interativa DEVE suportar o esquema de autorização por credencial portadora, permitindo que a usuária informe a credencial obtida na operação de autenticação e execute testes interativos diretamente nos recursos protegidos.
- **FR-003**: A exposição pública das rotas da documentação interativa e de sua especificação de contratos DEVE ser controlada por configuração de ambiente/perfil, permanecendo desativada quando não autorizada e sem jamais liberar qualquer operação de negócio sem autenticação válida.
- **FR-004**: O projeto DEVE incluir e versionar uma coleção completa e executável de validação cobrindo os fluxos dos domínios de Acesso/Conta, Clientes e Catálogo de Serviços, integralmente parametrizada por variáveis de ambiente (como endereço base, credenciais portadoras e identificadores dinâmicos de cliente e serviço).
- **FR-005**: A coleção versionada e seu modelo de variáveis de ambiente NÃO PODEM conter senhas reais, tokens fixos, chaves secretas de assinatura ou cadeias de conexão de produção embutidas no código ou nos arquivos versionados.
- **FR-006**: A coleção versionada DEVE cobrir explicitamente: autenticação válida (com captura e reutilização da credencial), autenticação com credenciais inválidas, acesso a operação protegida sem credencial ou com credencial inválida, ciclo completo de Clientes (criar, listar, buscar por nome/telefone, detalhar, atualizar, inativar, dados inválidos e identificador inexistente), ciclo completo de Catálogo de Serviços (cadastrar com categoria, nome/variação, preço padrão e dias de recorrência, listar com e sem filtro opcional por categoria e busca, detalhar, atualizar, inativar, dados inválidos e identificador inexistente) e isolamento cruzado entre duas profissionais distintas.
- **FR-007**: O projeto DEVE contar com uma bateria automatizada e reproduzível de testes integrados cobrindo ponta a ponta os contratos dos domínios de Acesso/Conta, Clientes e Catálogo de Serviços.
- **FR-008**: A bateria automatizada DEVE validar sequências ponta a ponta completas dos fluxos felizes (autenticação seguida das operações de perfil, Clientes e Catálogo de Serviços) confirmando persistência e integridade das respostas.
- **FR-009**: A bateria automatizada DEVE validar todos os cenários de erro obrigatórios nos três domínios: credencial ausente, malformada, adulterada ou expirada; credenciais de autenticação inválidas; cargas malformadas ou com campos obrigatórios ausentes ou fora das regras de validação; tipos de parâmetros incompatíveis; recursos inexistentes ou inativados; e tentativas de acesso cruzado entre cabeleireiras diferentes.
- **FR-010**: A bateria automatizada DEVE verificar que todas as respostas de sucesso e erro utilizam exclusivamente estruturas de contrato desacopladas das entidades internas de persistência e nunca expõem registros internos de armazenamento nem rastreamentos técnicos de erro.
- **FR-011**: O tratamento global de erros do sistema DEVE ser revisado frente aos cenários da bateria de testes e ajustado sempre que qualquer fluxo previsto ou caso de borda produzir falha interna inesperada do servidor, convertendo-a em código semântico adequado (entrada inválida, não autorizado, proibido, não encontrado, método/formato não suportado ou conflito) com corpo padronizado de erro.
- **FR-012**: Todos os fluxos previstos e casos de borda testados na Semana 2 DEVEM operar com zero ocorrências de falha interna inesperada do servidor.
- **FR-013**: A bateria de testes automatizados DEVE validar e comprovar que duas cabeleireiras distintas (Profissional A e Profissional B) mantêm isolamento estrito de domínio em todas as operações de listagem, busca, filtragem, detalhamento, atualização e inativação de clientes e serviços.
- **FR-014**: A suíte automatizada de testes DEVE ser organizada espelhando fielmente os módulos de domínio existentes (`auth`, `cliente`, `catalogo`), preservando integralmente a separação dos cinco domínios do sistema (`auth`, `cliente`, `catalogo`, `agenda` e `financeiro`).
- **FR-015**: Quaisquer ajustes na configuração da documentação interativa e no tratamento global de erros DEVEM seguir os padrões arquiteturais e de organização modular já adotados no projeto, sem criar módulos desnecessários e sem alterar contratos já validados nos cards anteriores sem necessidade.
- **FR-016**: Nenhum arquivo de teste automatizado, configuração versionada ou coleção de validação pode versionar segredos reais, senhas produtivas ou endereços restritos de produção.

### Key Entities

- **Especificação Interativa de Contratos**: Catálogo descritivo e executável das operações, parâmetros, contratos de entrada/saída, respostas de erro e esquema de autenticação portadora dos domínios da Semana 2.
- **Coleção de Cenários de Validação**: Conjunto estruturado e versionado de requisições agrupadas por domínio e por isolamento multiusuária, dependente exclusivamente de variáveis externas de ambiente para execução repetível.
- **Cenário Automatizado de Validação Integrada**: Caso de teste reproduzível que exercita o sistema completo por meio de suas interfaces públicas, validando contratos, códigos de resposta semânticos, regras de isolamento e ausência de falhas internas inesperadas.
- **Resposta Padronizada de Erro**: Estrutura uniforme devolvida pelo tratamento global sempre que uma requisição falha por validação, autenticação, autorização, formato inválido, conflito ou ausência de recurso, omitindo detalhes internos do servidor.
- **Domínios Validados (Usuária, Cliente e Serviço do Catálogo)**: Entidades de negócio já estabelecidas nos cards anteriores cujos fluxos operacionais e fronteiras de propriedade são exercitados e comprovados por esta entrega.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% das operações de Acesso/Conta, Clientes e Catálogo de Serviços ficam documentadas na interface interativa com suporte funcional à autenticação portadora e controle de exposição por configuração de ambiente, sem nenhuma rota de negócio acessível anonimamente.
- **SC-002**: 100% dos fluxos da Semana 2 (autenticação válida e inválida, proteção de rotas, ciclo completo de Clientes, ciclo completo de Catálogo de Serviços e isolamento entre duas profissionais) estão cobertos na coleção versionada e executam com sucesso usando apenas variáveis externas de ambiente, com 0 segredos ou credenciais reais fixas no repositório.
- **SC-003**: 100% da bateria de testes automatizados integrados executa de forma reproduzível e passa integralmente, cobrindo fluxos felizes ponta a ponta, cenários obrigatórios de erro, verificação de contratos desacoplados e espelhamento fiel dos pacotes modulares existentes.
- **SC-004**: 0 ocorrências de falha interna inesperada do servidor e 0 vazamentos de entidades internas de persistência ou rastreamentos técnicos em 100% dos fluxos positivos, negativos e casos de borda testados nos três domínios.
- **SC-005**: 100% das tentativas automatizadas e manuais de listagem, detalhamento, edição ou inativação cruzada entre duas cabeleireiras distintas são bloqueadas com resposta uniforme e 0 alterações ou vazamentos de dados de terceiros.
- **SC-006**: 100% da organização modular existente nos cinco domínios (`auth`, `cliente`, `catalogo`, `agenda` e `financeiro`) e 100% dos contratos já validados nos entregáveis anteriores permanecem preservados sem regressões.

## Assumptions

- Esta entrega consolida e valida exclusivamente os entregáveis da Semana 2 já especificados e implementados em `002-autenticacao-jwt-isolamento` (`[S2-01]`), `003-crud-clientes-isolamento` (`[S2-02]`) e `004-crud-catalogo-servicos` (`[S2-03]`), apoiando-se nas regras da [constitution.md](file:///c:/Users/leona/OneDrive/Desktop/JuJubas/.specify/memory/constitution.md); operações futuras de `agenda` e `financeiro` permanecem fora do escopo desta validação, com suas pastas e estruturas intactas.
- Adota-se um formato padrão amplamente compatível para a coleção versionada (Postman Collection v2.1, importável diretamente tanto no Postman quanto no Insomnia), acompanhado de um arquivo de ambiente modelo contendo apenas chaves e valores de exemplo sem segredos reais.
- O controle de visibilidade da documentação interativa reutiliza o mecanismo de configuração externa já existente no módulo de segurança, permitindo habilitar a interface em ambiente local/homologação para testes e mantê-la bloqueada em produção sem afetar a proteção padrão das operações de negócio.
- Os cenários de isolamento entre duas profissionais na coleção utilizam contas de teste parametrizadas via variáveis de ambiente externas (ou criadas dinamicamente quando o cadastro controlado estiver habilitado no ambiente de teste), preservando a política uniforme anti-enumeração definida em `[S2-01]`, `[S2-02]` e `[S2-03]`.
- Caso a revisão da bateria de testes identifique exceções não tratadas atualmente pelo manipulador global (como tipo de parâmetro inválido, ausência de parâmetro obrigatório, método não suportado ou rota inexistente), a correção deve reutilizar o manipulador global e o formato de erro padronizado já estabelecidos no módulo de autenticação/segurança, mantendo consistência em todo o monólito modular.
