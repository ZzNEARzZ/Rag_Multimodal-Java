package com.multimodal.jhon.chat;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * DTO para las peticiones de chat del usuario.
 *
 * @param sessionId   ID de la sesión (opcional, se genera si es null)
 * @param message     pregunta del usuario
 * @param documentIds IDs de documentos donde buscar (multitenancy)
 */
public record ChatRequestDto(
        String sessionId,
        @NotBlank String message,
        @NotEmpty List<String> documentIds) {

    /**
     * Crea una copia con un sessionId nuevo (útil cuando el cliente no lo envía).
     */
    public ChatRequestDto withSessionId(String newSessionId) {
        return new ChatRequestDto(newSessionId, this.message, this.documentIds);
    }
}
