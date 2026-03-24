package com.multimodal.jhon.chat;

import java.util.List;

/**
 * DTO para las respuestas del chat RAG.
 *
 * @param answer    respuesta generada por el LLM
 * @param sources   fuentes utilizadas (archivo + página/hoja)
 * @param sessionId ID de la sesión para tracking
 */
public record ChatResponseDto(
        String answer,
        List<String> sources,
        String sessionId) {
}
