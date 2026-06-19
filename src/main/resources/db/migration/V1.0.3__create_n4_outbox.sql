-- Tabela de Outbox para garantir a entrega dos pesos ao N4
CREATE TABLE n4_weight_outbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(50) NOT NULL,
    equipment_code VARCHAR(50) NOT NULL,
    container_id VARCHAR(50),
    weigh_value DOUBLE PRECISION,
    weigh_mode VARCHAR(20),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMP
);