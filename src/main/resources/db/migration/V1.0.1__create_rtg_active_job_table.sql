-- V1.0.1: Criação da tabela de controle de estado (Lock) dos RTGs

CREATE TABLE rtg_active_job (
    id BIGSERIAL PRIMARY KEY,

    -- A restrição UNIQUE garante a regra de negócio de 1 job ativo por máquina
    equipment_code VARCHAR(50) NOT NULL UNIQUE,

    unit_id VARCHAR(50),
    current_status VARCHAR(50) NOT NULL,
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    event_id VARCHAR(50),
    weigh_mode VARCHAR(20)
);

-- Índice focado no status para facilitar rotinas futuras de limpeza (ex: buscar todos "FINISHED")
CREATE INDEX idx_rtg_job_status ON rtg_active_job (current_status);
