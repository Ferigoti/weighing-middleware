-- Cria a tabela de configuração principal
CREATE TABLE rtg_config (
    equipment_code VARCHAR(50) PRIMARY KEY,
    opc_endpoint VARCHAR(255) NOT NULL,
    opc_namespace INT NOT NULL,
    security_policy VARCHAR(100) NOT NULL,
    keystore_base64 TEXT,
    keystore_password VARCHAR(255),
    is_active BOOLEAN
);

-- Cria a tabela filha para as tags (Chave composta para evitar duplicidade)
CREATE TABLE rtg_tags (
    equipment_code VARCHAR(50) NOT NULL,
    logical_name VARCHAR(100) NOT NULL,
    tag_address VARCHAR(255) NOT NULL,
    PRIMARY KEY (equipment_code, logical_name),
    CONSTRAINT fk_rtg_config FOREIGN KEY (equipment_code) REFERENCES rtg_config(equipment_code) ON DELETE CASCADE
);

