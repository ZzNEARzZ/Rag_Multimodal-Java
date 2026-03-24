package com.multimodal.jhon.document;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.multimodal.jhon.auth.UserEntity;
import com.multimodal.jhon.auth.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
@Slf4j
public class DocumentController {

    private final DocumentService documentService;
    private final UserRepository userRepository;

    /**
     * POST /api/v1/documents
     * Content-Type: multipart/form-data
     * Authorization: Bearer <jwt>
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails userDetails) {

        // Validaciones básicas
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        long maxSize = 50 * 1024 * 1024; // 50 MB
        if (file.getSize() > maxSize) {
            throw new ResponseStatusException(
                    HttpStatus.CONTENT_TOO_LARGE, "Archivo mayor a 50MB");
        }

        UserEntity user = userRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        try {
            DocumentEntity doc = documentService.processAndStore(file, user);
            return ResponseEntity.accepted() // 202: procesamiento puede tardar
                    .body(DocumentResponse.from(doc));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getMessage());
        } catch (IOException e) {
            log.error("Error en upload", e);
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Error procesando archivo");
        }
    }

    @GetMapping
    public ResponseEntity<List<DocumentResponse>> listMyDocuments(
            @AuthenticationPrincipal UserDetails userDetails) {
        // Solo documentos del usuario autenticado
        var docs = documentService.findByUserEmail(userDetails.getUsername());
        return ResponseEntity.ok(docs.stream().map(DocumentResponse::from).toList());
    }

    // DTO de respuesta
    public record DocumentResponse(
            UUID id, String fileName, String fileType,
            String status, LocalDateTime createdAt) {
        static DocumentResponse from(DocumentEntity e) {
            return new DocumentResponse(
                    e.getId(), e.getFileName(),
                    e.getFileType().name(), e.getStatus().name(),
                    e.getCreatedAt());
        }
    }

}
