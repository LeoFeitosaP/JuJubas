ALTER TABLE cliente
    ADD COLUMN ativo BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_cliente_usuario_ativo ON cliente (usuario_id, ativo);
