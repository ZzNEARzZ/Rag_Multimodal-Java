package com.multimodal.jhon.embedding;

import java.util.List;

import org.springframework.stereotype.Service;

import com.multimodal.jhon.document.DocumentEntity;

import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.filter.Filter;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmbeddingService {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingStore<TextSegment> embeddingStore;
    private final DocumentSplitter splitter;

    /**
     * Toma los segmentos extraídos del documento,
     * aplica chunking, genera embeddings y los guarda en pgvector.
     *
     * @param docEntity entidad del documento (para metadata)
     * @param segments  páginas/hojas extraídas del procesador
     */
    public void indexDocument(DocumentEntity docEntity, List<TextSegment> segments) {
        log.info("Indexando documento {} con {} segmentos",
                docEntity.getId(), segments.size());

        // Agregar metadata del documento a cada segmento
        List<TextSegment> enriched = segments.stream()
                .map(seg -> TextSegment.from(
                        seg.text(),
                        seg.metadata()
                                .put("document_id", docEntity.getId().toString())
                                .put("file_name", docEntity.getFileName())
                                .put("file_type", docEntity.getFileType().name())
                                .put("user_id", docEntity.getUser().getId().toString())))
                .toList();

        // Construir objetos Document de LangChain4j
        List<dev.langchain4j.data.document.Document> lcDocs = enriched.stream()
                .map(seg -> dev.langchain4j.data.document.Document.from(
                        seg.text(), seg.metadata()))
                .toList();

        // Aplicar chunking recursivo
        List<TextSegment> chunks = lcDocs.stream()
                .flatMap(doc -> splitter.split(doc).stream())
                .toList();

        log.info("Documento {} → {} chunks", docEntity.getId(), chunks.size());

        // Generar embeddings en lotes de 100 para no saturar la API
        int batchSize = 100;
        for (int i = 0; i < chunks.size(); i += batchSize) {
            List<TextSegment> batch = chunks.subList(i, Math.min(i + batchSize, chunks.size()));

            Response<List<Embedding>> embeddings = embeddingModel.embedAll(batch);

            embeddingStore.addAll(embeddings.content(), batch);
        }

        log.info("Documento {} indexado exitosamente", docEntity.getId());
    }

    /**
     * Búsqueda semántica filtrada por documentos del usuario.
     *
     * @param query       pregunta del usuario
     * @param documentIds IDs de documentos donde buscar (multitenancy)
     * @param maxResults  cuántos chunks recuperar (top-K)
     */
    public List<EmbeddingMatch<TextSegment>> search(
            String query, List<String> documentIds, int maxResults) {

        Embedding queryEmbedding = embeddingModel.embed(query).content();

        // Filtro: solo chunks de documentos del usuario
        if (documentIds == null || documentIds.isEmpty()) {
            throw new IllegalArgumentException("Se requiere al menos un documentId");
        }

        Filter filter = MetadataFilterBuilder.metadataKey("document_id").isEqualTo(documentIds.get(0));
        for (int i = 1; i < documentIds.size(); i++) {
            filter = filter.or(MetadataFilterBuilder.metadataKey("document_id").isEqualTo(documentIds.get(i)));
        }

        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .filter(filter)
                .maxResults(maxResults)
                .minScore(0.60) // descartar matches muy poco relevantes
                .build();

        return embeddingStore.search(request).matches();
    }

}
