-- Habilitar la extensión pgvector
CREATE EXTENSION IF NOT EXISTS vector;

-- Tabla de chunks con embeddings vectoriales
CREATE TABLE document_chunks (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id   UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    chunk_index   INT  NOT NULL,                    -- posición en el doc
    content       TEXT NOT NULL,                    -- texto del chunk
    embedding     vector(1536),                     -- OpenAI text-embedding-3-small
    page_number   INT,                              -- para citar la fuente
    metadata      JSONB DEFAULT '{}',               -- flexible: tabla, hoja, etc
    created_at    TIMESTAMP DEFAULT NOW()
);

-- Índice HNSW para búsqueda vectorial rápida (ANN)
-- HNSW >> IVFFlat para consultas con filtros (ej: por document_id)
CREATE INDEX idx_chunks_embedding ON document_chunks
  USING hnsw (embedding vector_cosine_ops)
  WITH (m = 16, ef_construction = 64);

CREATE INDEX idx_chunks_document_id ON document_chunks(document_id);