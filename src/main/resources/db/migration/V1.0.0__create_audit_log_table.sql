-- V1.0.0: Criação da tabela principal de auditoria do ECN4

CREATE TABLE ecn4_audit_log (
    id BIGSERIAL PRIMARY KEY,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    equipment_code VARCHAR(50),
    category INTEGER,
    processing_status VARCHAR(50) NOT NULL,
    raw_payload TEXT,
    system_message TEXT
);

-- Criar um índice para buscas rápidas (ex: procurar tudo de um RTG específico)
CREATE INDEX idx_audit_equipment ON ecn4_audit_log (equipment_code);
CREATE INDEX idx_audit_status ON ecn4_audit_log (processing_status);