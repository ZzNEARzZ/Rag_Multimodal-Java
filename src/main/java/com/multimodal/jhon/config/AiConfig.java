package com.multimodal.jhon.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.context.annotation.Primary;

import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;

@Configuration
public class AiConfig {

    @Value("${langchain4j.open-ai.embedding-model.api-key}")
    private String openAiApiKey;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Value("${spring.datasource.username}")
    private String datasourceUser;

    @Value("${spring.datasource.password}")
    private String datasourcePass;

    /**
     * Modelo de embeddings: convierte texto → vector de 1536 dimensiones
     */
    @Bean
    @Primary
    public EmbeddingModel embeddingModel() {
        return OpenAiEmbeddingModel.builder()
                .apiKey(openAiApiKey)
                .modelName("text-embedding-3-small") // $0.02 / 1M tokens
                .dimensions(1536)
                .build();
    }

    /**
     * Vector Store: pgvector en PostgreSQL
     * LangChain4j maneja la tabla 'langchain4j_embeddings' automáticamente
     */
    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        // Parsear la URL JDBC a formato requerido por pgvector connector
        return PgVectorEmbeddingStore.builder()
                .host("localhost")
                .port(5432)
                .database("ragdb")
                .user(datasourceUser)
                .password(datasourcePass)
                .table("document_chunks_lc4j") // tabla manejada por LC4j
                .dimension(1536)
                .createTable(true) // crea la tabla si no existe
                .build();
    }

    /**
     * Splitter de texto: divide documentos en chunks
     * Importante: Estos son CARACTERES, no tokens (porque no se inyectó
     * tokenizador).
     * 512 caracteres con 10% de overlap para no perder contexto en los bordes.
     */
    @Bean
    public DocumentSplitter documentSplitter() {
        return DocumentSplitters.recursive(
                512, // caracteres por chunk
                51 // overlap en caracteres
        );
    }

}
