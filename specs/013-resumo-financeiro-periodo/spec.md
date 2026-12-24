# Feature Specification: Resumo Financeiro por Período com Divisão 60/40 e Abatimento de Despesas

**Feature Branch**: `feature/funcoes-iniciais`  
**Created**: 2026-12-24  
**Status**: Draft  
**Input**: User description: "Implementar o card [S4-04] — Resumo Financeiro por período (divisão 60% Salão / 40% Profissional e abatimento de despesas) com isolamento de domínio por cabeleireira no projeto Software da Juju."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consulta do Resumo Financeiro por Período com Divisão 60/40 e Abatimento de Despesas (Priority: P1)

Como cabeleireira usuária do Software da Juju, quero consultar o resumo financeiro consolidado de um período informando data inicial e data final, para visualizar de forma imediata a quantidade de atendimentos concluídos, o faturamento bruto, a divisão de repasse (60% salão / 40% profissional), o total de despesas e o saldo líquido do meu salão.

**Why this priority**: A consolidação automática da receita, do repasse 60/40 e das despesas do período é o principal entregue de valor do módulo financeiro, eliminando cálculos manuais sujeitos a erro no fechamento do caixa.

**Independent Test**: Pode ser testada de forma independente com uma cabeleireira autenticada possuindo atendimentos concluídos e despesas cadastradas em um intervalo conhecido, conferindo todos os valores retornados (período efetivo, quantidade de atendimentos concluídos, faturamento bruto, parcela do salão de 60%, parcela da profissional de 40%, total de despesas e saldo líquido) com precisão exata de centavos.

**Acceptance Scenarios**:

1. **Given** uma cabeleireira autenticada com atendimentos concluídos e despesas registradas dentro de um período informado (com data inicial e data final válidas e inclusivas), **When** ela consulta o resumo financeiro desse período, **Then** o sistema retorna o período efetivamente consultado, a quantidade exata de atendimentos concluídos, o faturamento bruto (soma dos valores totais dos atendimentos concluídos), a parcela do salão (60% do faturamento bruto), a parcela da profissional (40% do faturamento bruto), o total de despesas do mesmo período e o saldo líquido calculado segundo a regra definida para o negócio, todos expressos em duas casas decimais com arredondamento monetário padrão (meio para cima).
2. **Given** atendimentos concluídos cujo faturamento bruto resulte em frações de centavo ao aplicar os percentuais de 60% e 40% (por exemplo, `100,01` ou `33,35`), **When** o resumo financeiro é calculado, **Then** os valores da parcela do salão e da parcela da profissional são arredondados pelo critério monetário padrão (meio para cima) em duas casas decimais, garantindo que a soma das duas parcelas reconstitui exatamente o faturamento bruto.

---

### User Story 2 - Filtragem Exclusiva de Atendimentos Concluídos e Período Padrão do Mês Corrente (Priority: P1)

Como cabeleireira, quero que apenas atendimentos efetivamente concluídos componham meu faturamento bruto — desconsiderando agendamentos futuros ou cancelados — e que, ao consultar o resumo sem informar datas, o sistema utilize automaticamente o mês civil corrente, para acompanhar com fidelidade o resultado financeiro atual sem precisar digitar o intervalo toda vez.

**Why this priority**: Incluir atendimentos agendados ou cancelados distorceria o fechamento de caixa e o cálculo de repasse; já o padrão do mês corrente simplifica o acompanhamento diário no celular.

**Independent Test**: Pode ser testada de forma independente criando atendimentos com situações concluída, agendada e cancelada dentro do mesmo período (incluindo registros nos primeiros e últimos instantes das datas-limite), bem como executando a consulta sem informar datas para confirmar que o intervalo efetivo corresponde ao primeiro e ao último dia do mês civil atual.

**Acceptance Scenarios**:

1. **Given** atendimentos da cabeleireira autenticada no período com situações concluída, agendada e cancelada (todos com valores monetários positivos preenchidos), **When** ela consulta o resumo financeiro do período, **Then** apenas os atendimentos concluídos são contabilizados na quantidade e somados no faturamento bruto, excluindo integralmente atendimentos agendados e cancelados.
2. **Given** atendimentos concluídos registrados no primeiro instante do dia da data inicial (`00:00:00`), no último instante do dia da data final (`23:59:59`), um instante antes da data inicial e um instante após a data final, **When** o resumo financeiro é consultado para esse período, **Then** os atendimentos nos dois limites inclusivos entram no cálculo e os registros fora da janela ficam excluídos.
3. **Given** uma solicitação de resumo financeiro enviada sem informar data inicial nem data final, **When** o sistema processa a consulta, **Then** ele aplica automaticamente o mês civil corrente (do dia 1 ao último dia do mês atual, inclusive) e informa esse período efetivo na resposta.

---

### User Story 3 - Proteção de Acesso, Isolamento Estrito Entre Cabeleireiras e Validação de Períodos (Priority: P1)

Como cabeleireira e responsável pelos números do meu salão, quero a garantia absoluta de que somente solicitações autenticadas possam consultar o resumo financeiro, de que meus números considerem apenas os meus próprios atendimentos e despesas, e de que períodos inválidos, incompletos ou malformados sejam rejeitados com mensagens claras e padronizadas.

**Why this priority**: Informações financeiras são altamente sensíveis; exigir credencial válida, impedir qualquer vazamento ou contaminação cruzada entre profissionais e rejeitar filtros inconsistentes de forma previsível são requisitos invioláveis da plataforma.

**Independent Test**: Pode ser testada de forma independente executando consultas sem credencial ou com credencial inválida/expirada, simulando duas cabeleireiras distintas (Profissional A e Profissional B) com atendimentos concluídos e despesas nas mesmas datas, e enviando períodos invertidos, incompletos ou com datas malformadas.

**Acceptance Scenarios**:

1. **Given** uma solicitação de resumo financeiro enviada sem credencial de acesso, com formato inválido, com assinatura adulterada ou com prazo expirado, **When** ela alcança o sistema, **Then** o acesso é bloqueado imediatamente como não autorizado antes de executar qualquer cálculo ou consulta de negócio.
2. **Given** atendimentos concluídos e despesas cadastrados tanto para a Profissional A quanto para a Profissional B no mesmo período, **When** a Profissional A consulta o resumo financeiro (mesmo que tente enviar o identificador de outra profissional nos parâmetros), **Then** o sistema ignora qualquer referência externa e consolida exclusivamente os atendimentos concluídos e as despesas pertencentes à Profissional A.
3. **Given** uma solicitação com data inicial posterior à data final, com apenas uma das duas datas informada (período incompleto) ou com data em formato inválido, **When** o sistema valida o período, **Then** a consulta é rejeitada com mensagem clara e padronizada de erro de validação, sem falhas internas inesperadas do servidor.

---

### User Story 4 - Consolidação Segura de Períodos Sem Movimentação ou Com Despesas Superiores à Receita (Priority: P2)

Como cabeleireira, quero que períodos sem movimentação exibam todos os valores zerados (`0,00`) e contagem zero em vez de campos vazios ou erros, e que períodos em que minhas despesas superarem a receita exibam fielmente o saldo líquido negativo, para ter sempre uma visão confiável e consistente do meu resultado.

**Why this priority**: Meses iniciais, férias ou semanas com compra de estoque costumam apresentar ausência de atendimentos concluídos ou despesas acima da receita; o resumo precisa permanecer exato e previsível nessas situações.

**Independent Test**: Pode ser testada de forma independente consultando um período vazio (sem atendimentos concluídos e sem despesas) e um período com apenas despesas (ou despesas maiores que a receita apurada), verificando valores zerados com duas casas decimais no primeiro caso e saldo líquido negativo preciso no segundo.

**Acceptance Scenarios**:

1. **Given** um período sem nenhum atendimento concluído e sem nenhuma despesa para a cabeleireira autenticada (mesmo havendo atendimentos agendados ou cancelados no intervalo), **When** ela consulta o resumo financeiro, **Then** o sistema responde com sucesso retornando quantidade de atendimentos concluídos igual a `0` e todos os valores monetários iguais a `0,00` (nunca ausentes).
2. **Given** um período contendo despesas cadastradas e nenhum atendimento concluído (ou com total de despesas superior à base de receita considerada no cálculo do saldo líquido), **When** a cabeleireira consulta o resumo financeiro, **Then** o faturamento bruto e as parcelas de 60% e 40% refletem exatamente a receita concluída (`0,00` quando não houver), o total de despesas soma todos os gastos do período e o saldo líquido é apresentado com valor negativo exato em duas casas decimais.

---

### Edge Cases

- **Período totalmente sem movimentação**: quando não houver atendimentos concluídos nem despesas no período, todos os campos monetários devem retornar `0,00` (em duas casas decimais, nunca ausentes) e a quantidade de atendimentos concluídos deve ser `0`.
- **Apenas despesas no período**: quando houver despesas e zero atendimentos concluídos, faturamento bruto e parcelas de 60% e 40% devem ser `0,00`, total de despesas deve refletir a soma real e o saldo líquido deve refletir o valor negativo correspondente.
- **Atendimentos concluídos com valor zero**: atendimentos concluídos cujo valor total seja `0,00` devem ser contabilizados na quantidade de atendimentos concluídos, contribuindo com `0,00` ao faturamento bruto.
- **Exclusão de agendados e cancelados**: atendimentos com situação agendada ou cancelada dentro do período jamais entram na contagem nem no faturamento bruto, mesmo possuindo valores positivos preenchidos.
- **Limites exatos de data e hora**: atendimentos concluídos às `00:00:00` da data inicial e às `23:59:59` da data final pertencem ao período; registros em instantes anteriores à data inicial ou posteriores à data final ficam fora.
- **Período de um único dia**: quando a data inicial for igual à data final, o resumo consolida exclusivamente os atendimentos concluídos e as despesas daquele dia civil.
- **Período padrão do mês corrente**: quando ambas as datas forem omitidas, o intervalo efetivo deve abranger do dia 1 ao último dia do mês civil atual, respeitando corretamente meses com 28, 29 (ano bissexto), 30 ou 31 dias.
- **Período inválido, incompleto ou malformado**: data inicial posterior à data final, apenas uma das datas informada ou texto que não represente data válida de calendário devem ser rejeitados com erro de validação claro e padronizado.
- **Arredondamento monetário e consistência da soma 60/40**: valores com dízimas ao multiplicar por 60% e 40% (como `0,01`, `100,01` ou `33,35`) devem ser arredondados pelo critério monetário padrão (meio para cima) em duas casas decimais, assegurando que a soma das duas parcelas iguale exatamente o faturamento bruto em centavos.
- **Despesas excluídas anteriormente**: despesas removidas definitivamente pela cabeleireira (conforme `[S4-03]`) não podem mais compor o total de despesas nem abater o saldo líquido do período.
- **Tentativa de falsificação de proprietária e isolamento entre contas**: qualquer parâmetro externo tentando indicar outra cabeleireira deve ser ignorado; profissionais com movimentações idênticas nas mesmas datas mantêm seus resumos completamente isolados.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema DEVE disponibilizar uma consulta de resumo financeiro consolidado por período (data inicial e data final, ambos os limites inclusivos), retornando o período efetivamente considerado, a quantidade de atendimentos concluídos, o faturamento bruto, a parcela do salão (60%), a parcela da profissional (40%), o total de despesas e o saldo líquido.
- **FR-002**: Quando ambas as datas do período forem omitidas, o sistema DEVE assumir automaticamente o mês civil corrente (do primeiro ao último dia do mês atual, inclusive) e retornar essas datas efetivas no resumo.
- **FR-003**: O sistema DEVE validar os parâmetros de período informados, rejeitando com erro de validação claro e padronizado solicitações com data inicial posterior à data final, com apenas uma das duas datas informada (período incompleto) ou com datas em formato inválido.
- **FR-004**: O sistema DEVE calcular o faturamento bruto como a soma monetária exata dos valores totais de todos os atendimentos pertencentes à cabeleireira autenticada dentro do período (desde o início da data inicial até o fim da data final) cuja situação seja estritamente concluída — excluindo obrigatoriamente atendimentos agendados e cancelados — e contabilizar a quantidade exata desses atendimentos concluídos.
- **FR-005**: O sistema DEVE calcular a divisão de repasse sobre o faturamento bruto em exatos 60% para a parcela do salão e 40% para a parcela da profissional, empregando aritmética monetária exata com escala fixa de duas casas decimais e arredondamento monetário padrão (meio para cima).
- **FR-006**: O sistema DEVE calcular o total de despesas como a soma monetária exata dos valores de todas as despesas operacionais vigentes da cabeleireira autenticada cuja data esteja compreendida entre a data inicial e a data final (inclusive).
- **FR-007**: O sistema DEVE calcular o saldo líquido do período com aritmética monetária exata em duas casas decimais como a parcela do salão (60% do faturamento bruto) abatida do total de despesas do mesmo período, preservando fielmente valores negativos quando o total de despesas superar a parcela do salão.
- **FR-008**: Quando não houver atendimentos concluídos e/ou despesas no período consultado, o sistema DEVE retornar `0,00` (em duas casas decimais, nunca valores ausentes) para os montantes correspondentes e `0` para a quantidade de atendimentos concluídos.
- **FR-009**: O sistema DEVE exigir credencial autenticada válida na consulta do resumo financeiro, bloqueando imediatamente solicitações sem credencial ou com credencial inválida, adulterada ou expirada antes de executar qualquer regra de negócio.
- **FR-010**: O sistema DEVE garantir isolamento estrito de domínio por cabeleireira, filtrando tanto os atendimentos concluídos quanto as despesas exclusivamente pela identidade da profissional extraída do contexto centralizado de autenticação do domínio de Acesso/Conta e ignorando qualquer identificador externo eventualmente informado.
- **FR-011**: O sistema DEVE retornar exclusivamente uma estrutura dedicada de saída desacoplada das entidades internas de persistência, sem expor estruturas internas ou dados sensíveis da conta.
- **FR-012**: O sistema DEVE tratar globalmente e de forma padronizada todos os erros previstos (período invertido, incompleto ou malformado, credencial ausente ou inválida), sem expor rastreamentos internos e sem produzir falhas internas inesperadas do servidor.
- **FR-013**: A funcionalidade de resumo financeiro DEVE permanecer integralmente encapsulada no domínio Financeiro, consultando os dados de atendimentos concluídos do domínio Agenda sem criar dependências circulares entre domínios e preservando a separação modular dos cinco domínios funcionais (Acesso/Conta, Clientes, Catálogo, Agenda e Financeiro).
- **FR-014**: A entrega DEVE incluir cobertura automatizada espelhando a estrutura do domínio Financeiro, validando precisão monetária dos cálculos (faturamento bruto, 60%, 40%, despesas e saldo líquido), exclusão de atendimentos agendados e cancelados, período sem movimentação retornando `0,00`, período padrão do mês corrente, validação de intervalo inválido, incompleto ou malformado, exigência de credencial válida e isolamento estrito entre cabeleireiras.
- **FR-015**: A entrega DEVE atualizar a coleção versionada de verificação manual do projeto adicionando os cenários do resumo financeiro (consulta com período válido e cenário de intervalo inválido), reutilizando as variáveis de ambiente já existentes sem credenciais fixas.

### Key Entities

- **Resumo Financeiro do Período** (domínio Financeiro): Visão consolidada sob demanda contendo data inicial efetiva, data final efetiva, quantidade de atendimentos concluídos, faturamento bruto, parcela do salão (60%), parcela da profissional (40%), total de despesas e saldo líquido.
- **Atendimento Concluído** (domínio Agenda): Registro de atendimento pertencente à cabeleireira autenticada com situação estritamente concluída, data/hora dentro do período e valor total preservado a partir dos preços praticados dos serviços (conforme `[S3-02]` e `[S3-03]`).
- **Despesa Operacional** (domínio Financeiro): Custo operacional vigente pertencente à cabeleireira autenticada com data dentro do período e valor monetário exato (conforme `[S4-03]`).
- **Usuária (Cabeleireira Proprietária)** (domínio de Acesso/Conta): Identidade profissional autenticada resolvida exclusivamente a partir do contexto de segurança da solicitação, definindo a fronteira estrita de isolamento dos cálculos financeiros.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos resumos financeiros consultados em cenários de verificação apresentam faturamento bruto, parcela do salão (60%), parcela da profissional (40%), total de despesas e saldo líquido exatos em centavos (incluindo retorno `0,00` sem valores ausentes em períodos vazios e sinal negativo exato quando as despesas superarem a base de receita).
- **SC-002**: 100% dos atendimentos em situação agendada ou cancelada ficam excluídos do faturamento bruto e da contagem de atendimentos concluídos em qualquer janela consultada.
- **SC-003**: 100% das solicitações com período invertido (`data inicial` posterior à `data final`), incompleto (apenas uma data informada) ou com data malformada são rejeitadas com mensagens claras e padronizadas de validação, com 0 falhas internas inesperadas do servidor.
- **SC-004**: Em cenários automatizados envolvendo múltiplas profissionais independentes, 100% das consultas refletem apenas os atendimentos e despesas da cabeleireira autenticada, com 0 vazamentos ou contaminação cruzada de valores entre contas, e 100% das solicitações sem credencial válida são bloqueadas antes do processamento de negócio.
- **SC-005**: 100% das consultas de resumo financeiro retornam resultado em menos de 1 segundo para um histórico típico de salão (até 2.000 atendimentos e 2.000 despesas por profissional).
- **SC-006**: 100% dos artefatos de resumo financeiro permanecem encapsulados no domínio Financeiro sem dependências circulares entre domínios, e 100% dos cenários adicionados à coleção versionada de verificação manual operam com variáveis de ambiente sem credenciais fixas.

## Assumptions

- Esta especificação apoia-se nas entregas anteriores do projeto: modelagem de domínio (`001-entidades-dominio`), autenticação e isolamento de domínio (`[S2-01]`), registro e preservação de preços em atendimentos (`[S3-02]`), transições de situação do atendimento (`[S3-03]`) e gestão completa de despesas (`[S4-03]`).
- Quando ambas as datas do período são omitidas, adota-se o mês civil corrente (do primeiro ao último dia do mês atual, inclusive) como período padrão; quando apenas uma das datas é informada, a consulta é rejeitada para evitar janelas temporais ambíguas.
- A filtragem de atendimentos por período abrange todo o intervalo horário desde o início da data inicial (`00:00:00`) até o fim da data final (`23:59:59`), alinhando-se exatamente à data de calendário das despesas.
- A divisão 60% / 40% sobre o faturamento bruto com arredondamento monetário padrão (meio para cima) em duas casas decimais garante matematicamente que a soma das parcelas reconstitui exatamente o faturamento bruto para qualquer montante em centavos.
- O saldo líquido abate o total de despesas operacionais da parcela do salão (60% do faturamento bruto), alinhado à divisão 60/40 e ao modelo de despesas operacionais estabelecido em `[S4-03]`, mantendo todos os componentes (faturamento bruto, 60% salão, 40% profissional, total de despesas e saldo líquido) explicitamente expostos no resumo.
- Saldos líquidos negativos são um resultado legítimo do negócio quando o total de despesas supera a parcela do salão no período e devem ser exibidos fielmente com sinal negativo.
- As definições técnicas de rota, nomes exatos dos parâmetros e campos de saída, estratégia de consulta agregada e estrutura detalhada dos cenários na coleção versionada de verificação manual serão definidas na fase de planejamento técnico (`/speckit.plan`).
