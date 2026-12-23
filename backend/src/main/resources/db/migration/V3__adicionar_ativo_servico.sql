ALTER TABLE servico
    ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_servico_usuario_ativo ON servico (usuario_id, ativo);
