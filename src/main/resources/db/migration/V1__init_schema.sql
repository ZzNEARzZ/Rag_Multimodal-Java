-- Tabla de usuarios (necesaria para FK en documentos)
CREATE TABLE users (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email       VARCHAR(255) UNIQUE NOT NULL,
    password    VARCHAR(255) NOT NULL,
    name        VARCHAR(100),
    role        VARCHAR(20) DEFAULT 'USER',
    created_at  TIMESTAMP DEFAULT NOW()
);

-- Tabla principal de documentos subidos
CREATE TABLE documents (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    file_name    VARCHAR(255) NOT NULL,
    file_type    VARCHAR(20)  NOT NULL,   -- PDF, EXCEL, IMAGE
    file_size    BIGINT,
    storage_path VARCHAR(500) NOT NULL,
    status       VARCHAR(20) DEFAULT 'PROCESSING', -- PROCESSING, READY, FAILED
    page_count   INT,
    created_at   TIMESTAMP DEFAULT NOW(),
    updated_at   TIMESTAMP DEFAULT NOW()
);

-- Índice para consultas por usuario (más frecuentes)
CREATE INDEX idx_documents_user_id ON documents(user_id);
CREATE INDEX idx_documents_status  ON documents(status);