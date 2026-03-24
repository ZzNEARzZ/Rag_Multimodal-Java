package com.multimodal.jhon.document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.multimodal.jhon.auth.UserEntity;
import com.multimodal.jhon.document.processor.ExcelProcessor;
import com.multimodal.jhon.document.processor.PdfProcessor;
import com.multimodal.jhon.embedding.EmbeddingService;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class DocumentService {
    private final DocumentRepository documentRepo;
    private final EmbeddingService embeddingService;
    private final PdfProcessor pdfProcessor;
    private final ExcelProcessor excelProcessor;
    private final Tika tika = new Tika();

    @Value("${storage.upload-dir}")
    private String uploadDir;

    /**
     * Punto de entrada: recibe el MultipartFile del controller,
     * detecta tipo, extrae texto, genera chunks y embeddings.
     */
    public DocumentEntity processAndStore(MultipartFile file, UserEntity user)
            throws IOException {

        // 1. Detectar tipo real (no confiar en extensión del cliente)
        byte[] bytes = file.getBytes();
        String mimeType = tika.detect(bytes, file.getOriginalFilename());
        DocumentEntity.FileType fileType = detectFileType(mimeType);

        // 2. Guardar archivo físico
        String storagePath = saveFileToDisk(bytes, file.getOriginalFilename());

        // 3. Crear registro en BD
        DocumentEntity doc = DocumentEntity.builder()
                .user(user)
                .fileName(file.getOriginalFilename())
                .fileType(fileType)
                .fileSize(file.getSize())
                .storagePath(storagePath)
                .status(DocumentEntity.DocumentStatus.PROCESSING)
                .build();
        doc = documentRepo.save(doc);

        // 4. Extraer texto según tipo
        try {
            List<TextSegment> segments = extractText(bytes, fileType);
            // 5. Chunking + embeddings → pgvector
            embeddingService.indexDocument(doc, segments);
            doc.setStatus(DocumentEntity.DocumentStatus.READY);
        } catch (Exception e) {
            log.error("Error procesando documento {}: {}", doc.getId(), e.getMessage());
            doc.setStatus(DocumentEntity.DocumentStatus.FAILED);
        }

        return documentRepo.save(doc);
    }

    private List<TextSegment> extractText(byte[] bytes, DocumentEntity.FileType type)
            throws IOException {
        return switch (type) {
            case PDF -> {
                var pages = pdfProcessor.extract(bytes);
                yield pages.stream()
                        .map(p -> TextSegment.from(
                                p.getContent(),
                                Metadata.from("page", String.valueOf(p.getPageNumber()))))
                        .toList();
            }
            case EXCEL -> {
                var sheets = excelProcessor.extract(bytes);
                yield sheets.stream()
                        .map(s -> TextSegment.from(
                                s.getContent(),
                                Metadata.from("sheet", s.getSheetName())))
                        .toList();
            }
            default -> throw new UnsupportedOperationException("Tipo no soportado: " + type);
        };
    }

    private DocumentEntity.FileType detectFileType(String mime) {
        if (mime.contains("pdf"))
            return DocumentEntity.FileType.PDF;
        if (mime.contains("excel") ||
                mime.contains("spreadsheet"))
            return DocumentEntity.FileType.EXCEL;
        if (mime.startsWith("image/"))
            return DocumentEntity.FileType.IMAGE;
        throw new IllegalArgumentException("Tipo no soportado: " + mime);
    }

    private String saveFileToDisk(byte[] bytes, String fileName) throws IOException {
        Path dir = Path.of(uploadDir);
        Files.createDirectories(dir);
        // Clean original file name
        String cleanName = fileName != null ? fileName.replaceAll("[^a-zA-Z0-9.-]", "_") : "unnamed";
        String unique = UUID.randomUUID() + "_" + cleanName;
        Path dest = dir.resolve(unique);
        Files.write(dest, bytes);
        return dest.toString();
    }

    public List<DocumentEntity> findByUserEmail(String email) {
        return documentRepo.findByUser_Email(email);
    }
}
