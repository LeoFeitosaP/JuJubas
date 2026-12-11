# Constitution — Software da Juju

Este documento define os princípios arquiteturais, padrões técnicos e regras de negócio inegociáveis do projeto **Software da Juju**. Toda nova feature, especificação (SDD) e código gerado para Backend ou Frontend deve respeitar estas diretrizes.

---

## 1. Visão do Produto e Princípios Fundamentais

- **Custo Operacional Zero:** Toda a stack de desenvolvimento, banco de dados, mensageria e hospedagem deve operar em planos 100% gratuitos, sem taxas de lojas de aplicativos ou APIs pagas (ex.: integração com WhatsApp via links `wa.me`).
- **Pragmatismo de MVP:** Priorizar simplicidade, manutenibilidade e velocidade de entrega sobre abstrações complexas (sem microsserviços e sem over-engineering).
- **Spec-Driven Development (SDD):** Nenhuma tarefa é considerada concluída sem atender integralmente aos seus critérios objetivos de conclusão (*Definition of Done*).

---

## 2. Stack Tecnológica Obrigatória

- **Backend:** Java 21+, Spring Boot 3 (Spring Web, Spring Data JPA, Spring Security, Validation), Maven.
- **Banco de Dados:** PostgreSQL gerenciado na nuvem (Supabase ou Neon), versionado via **Flyway**.
- **Frontend:** React + Vite + TypeScript + Tailwind CSS + **shadcn/ui**, empacotado como **PWA** (`vite-plugin-pwa`).
- **Hospedagem (Produção):**
  - Backend: Docker no Render, Koyeb ou Oracle Cloud Free Tier.
  - Frontend: Vercel ou Netlify (com HTTPS nativo obrigatório para PWA).

---

## 3. Arquitetura e Padrões de Backend

- **Estilo Arquitetural:** **Monólito Modular** em um único projeto Spring Boot, organizado por pacotes de domínio:
  - `auth` (autenticação, JWT e usuário)
  - `cliente` (CRM e dados cadastrais)
  - `catalogo` (serviços, categorias e recorrência)
  - `agenda` (atendimentos, itens e ficha técnica)
  - `financeiro` (despesas e fechamento 60/40)
- **Organização Interna:** Camadas clássicas (`Controller` → `Service` → `Repository`) e entidades JPA por módulo, evitando boilerplate desnecessário.
- **Banco de Dados e Migrations:**
  - Toda alteração de schema deve ser feita exclusivamente via scripts versionados do **Flyway** (`src/main/resources/db/migration/V{N}__{descricao}.sql`).
  - O Hibernate deve operar com `spring.jpa.hibernate.ddl-auto=validate`.
- **Configuração e Segredos:**
  - Credenciais (URL JDBC, usuário, senha, segredo JWT, origens CORS) nunca podem ser commitadas no código-fonte.
  - Localmente via arquivo `.env` (ignorado no `.gitignore`); em produção via variáveis de ambiente do provedor.

---

## 4. Segurança e Isolamento de Dados

- **Autenticação Stateless:** Spring Security com validação de token JWT via header `Authorization: Bearer <token>`.
- **Isolamento por Conta (`usuario_id`):**
  - Cada cabeleireira possui uma conta (`Usuario`) no módulo `auth`.
  - Todas as entidades raiz (`Cliente`, `Servico`, `Atendimento`, `Despesa`) pertencem obrigatoriamente a um `usuario_id`.
  - Toda consulta, criação, edição ou exclusão nos `Services` e `Repositories` deve filtrar pelo ID da usuária autenticada extraído do token JWT, impedindo acesso cruzado entre contas.
- **CORS:** Liberado explicitamente apenas para as origens do frontend (ambiente local e URL de produção na Vercel/Netlify).

---

## 5. Regras de Negócio e Modelagem Invioláveis

- **Precisão Monetária e Temporal:**
  - Valores monetários devem usar `BigDecimal` em Java e `NUMERIC(10, 2)` no PostgreSQL. Nunca usar `float` ou `double` para dinheiro.
  - Datas e horários devem usar `LocalDate` e `LocalDateTime`.
- **Contrato de API (DTOs):**
  - Controllers nunca devem receber ou retornar entidades JPA (`@Entity`) diretamente; usar sempre DTOs de entrada (com Bean Validation) e DTOs de saída.
- **Preservação de Histórico (`ItemAtendimento`):**
  - Ao registrar serviços em um `Atendimento`, o `preco_padrao` vigente do `Servico` deve ser copiado para `ItemAtendimento.preco_praticado`. Alterações futuras no catálogo não podem modificar valores de atendimentos passados.
  - O `Atendimento.valor_total` deve refletir a soma dos `preco_praticado` de seus itens.
- **Ciclo de Vida do Atendimento:**
  - Status permitidos (`StatusAtendimento`): `AGENDADO`, `CONCLUIDO`, `CANCELADO`.
  - Apenas atendimentos com status `CONCLUIDO` entram no faturamento financeiro e no cálculo de retornos pendentes.
  - A **Ficha Técnica** (`anotacoes_tecnicas`) fica vinculada ao `Atendimento` e compõe o histórico cronológico no perfil da cliente.
- **Regra Financeira (60% / 40%):**
  - O resumo financeiro por período soma o `valor_total` dos atendimentos `CONCLUIDO`, calcula a divisão **60% salão / 40% profissional** e abate o total de `Despesa` do mesmo período para apurar o saldo líquido.
- **Recorrência e Aniversariantes:**
  - **Retornos Pendentes:** atendimentos `CONCLUIDO` onde `data_atendimento + servico.dias_recorrencia <= hoje` e sem agendamento futuro para a mesma cliente.
  - **Aniversariantes:** filtragem por dia e mês de `data_nascimento` (ignorando o ano e tratando valores nulos sem erro).

---

## 6. Arquitetura e Padrões de Frontend & PWA

- **Base Técnica:** React + Vite + TypeScript estrito + Tailwind CSS + **shadcn/ui**.
- **Design System e Responsividade:**
  - Abordagem **mobile-first** (testada a partir de `375px` de largura até desktop, sem scroll horizontal).
  - Navegação adaptativa: menu inferior no mobile e barra lateral no desktop.
  - Identidade visual definida por variáveis CSS globais (paleta de cores e tipografia do salão) aplicadas sobre os componentes padrão do `shadcn/ui`, sem animações complexas que atrasem o MVP.
- **Comunicação com a API:**
  - Cliente HTTP centralizado lendo a URL base de `VITE_API_URL`.
  - Injeção automática do token JWT nas requisições protegidas e redirecionamento automático para `/login` em respostas `401`.
- **Atalhos de WhatsApp (Custo Zero):**
  - Botões nos cards de *Retornos Pendentes* e *Aniversariantes* devem abrir `https://wa.me/55{telefone_sanitizado}?text={mensagem_url_encoded}`, removendo parênteses, traços e espaços do telefone antes de montar o link.
- **PWA (Instalável):**
  - Configurado com `vite-plugin-pwa`, `manifest.json` (`display: standalone`, ícones e cores do salão) e Service Worker ativo em produção, passando sem avisos críticos no Lighthouse.

---

## 7. Qualidade, Validação e Deploy

- Endpoints devem validar payloads de entrada e retornar códigos HTTP semânticos (`400`, `401`, `403`, `404`), com zero `500 Internal Server Error` nos fluxos previstos.
- Repositório organizado com `.gitignore` adequado por stack e `README` atualizado com instruções de execução local.
- Entregas semanais guiadas pelo quadro Kanban/SDD, validando ponta a ponta em smartphone real antes da entrega final.