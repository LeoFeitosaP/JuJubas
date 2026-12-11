-- 1. Conta da cabeleireira (módulo auth)
CREATE TABLE usuario (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome       VARCHAR(150) NOT NULL,
    email      VARCHAR(150) NOT NULL UNIQUE,
    senha_hash VARCHAR(255) NOT NULL,
    criado_em  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Clientes do salão
CREATE TABLE cliente (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id         BIGINT NOT NULL,
    nome               VARCHAR(150) NOT NULL,
    telefone           VARCHAR(20) NOT NULL,
    data_nascimento    DATE,
    observacoes_gerais TEXT,
    CONSTRAINT fk_cliente_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
);

-- 3. Catálogo de serviços e variações
CREATE TABLE servico (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id       BIGINT NOT NULL,
    categoria        VARCHAR(150) NOT NULL,
    nome_variacao    VARCHAR(150) NOT NULL,
    preco_padrao     NUMERIC(10, 2) NOT NULL,
    dias_recorrencia INTEGER,
    CONSTRAINT fk_servico_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
);

-- 4. Atendimento (Agenda + Ficha técnica)
CREATE TABLE atendimento (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id         BIGINT NOT NULL,
    cliente_id         BIGINT NOT NULL,
    data_hora          TIMESTAMP NOT NULL,
    status             VARCHAR(50) NOT NULL DEFAULT 'AGENDADO',
    valor_total        NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    anotacoes_tecnicas TEXT,
    CONSTRAINT fk_atendimento_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE,
    CONSTRAINT fk_atendimento_cliente FOREIGN KEY (cliente_id) REFERENCES cliente (id),
    CONSTRAINT chk_atendimento_status CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO'))
);

-- 5. Itens do atendimento
CREATE TABLE item_atendimento (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    atendimento_id  BIGINT NOT NULL,
    servico_id      BIGINT NOT NULL,
    preco_praticado NUMERIC(10, 2) NOT NULL,
    CONSTRAINT fk_item_atendimento FOREIGN KEY (atendimento_id) REFERENCES atendimento (id) ON DELETE CASCADE,
    CONSTRAINT fk_item_servico FOREIGN KEY (servico_id) REFERENCES servico (id)
);

-- 6. Despesas do salão
CREATE TABLE despesa (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    descricao  VARCHAR(255) NOT NULL,
    valor      NUMERIC(10, 2) NOT NULL,
    data       DATE NOT NULL,
    categoria  VARCHAR(100),
    CONSTRAINT fk_despesa_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
);

-- Indices para otimizar consultas
CREATE INDEX idx_cliente_usuario     ON cliente (usuario_id);
CREATE INDEX idx_servico_usuario     ON servico (usuario_id);
CREATE INDEX idx_atendimento_usuario ON atendimento (usuario_id);
CREATE INDEX idx_despesa_usuario     ON despesa (usuario_id);
