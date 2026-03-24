package com.multimodal.jhon.chat;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.multimodal.jhon.embedding.EmbeddingService;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class RagService {

    private final EmbeddingService embeddingService;
    private final ChatLanguageModel chatModel;
    private final ConversationSession conversationSession;

    // Prompt del sistema: define el comportamiento del asistente
    private static final String SYSTEM_PROMPT = """
            Eres un asistente experto que responde preguntas basándote
            EXCLUSIVAMENTE en los documentos proporcionados por el usuario.

            REGLAS:
            1. Responde SOLO con información presente en los fragmentos de contexto.
            2. Si la información no está en los documentos, di claramente:
               "No encontré esa información en los documentos cargados."
            3. Cita siempre el documento y página/hoja de donde obtienes la información.
            4. Responde en el mismo idioma que la pregunta del usuario.
            5. Sé conciso pero completo. Usa listas cuando sea apropiado.
            """;

    /**
     * Proceso RAG completo:
     * 1. Busca chunks relevantes en pgvector
     * 2. Construye contexto con los chunks
     * 3. Envía historial + contexto + pregunta al LLM
     * 4. Devuelve la respuesta y actualiza el historial
     *
     * @param request DTO con sessionId, message y documentIds
     * @return respuesta del LLM con fuentes citadas
     */
    public ChatResponseDto chat(ChatRequestDto request) {
        String sessionId = request.sessionId();
        String query = request.message();

        log.info("Chat sesión={}, query='{}'", sessionId, query);

        // ── 1. Recuperar chunks relevantes ────────────────────
        List<EmbeddingMatch<TextSegment>> matches =
                embeddingService.search(query, request.documentIds(), 5);

        if (matches.isEmpty()) {
            String fallback = "No encontré información relevante en los "
                    + "documentos cargados para tu pregunta.";
            conversationSession.addUserMessage(sessionId, query);
            conversationSession.addAssistantMessage(sessionId, fallback);
            return new ChatResponseDto(fallback, List.of(), sessionId);
        }

        // ── 2. Construir contexto con los chunks ──────────────
        String context = buildContext(matches);

        // ── 3. Construir lista de mensajes para el LLM ────────
        List<ChatMessage> messages = new ArrayList<>();

        // Mensaje de sistema con las reglas
        messages.add(SystemMessage.from(SYSTEM_PROMPT));

        // Historial reciente (últimos 6 mensajes = 3 turnos)
        messages.addAll(
                conversationSession.getRecentHistory(sessionId, 6));

        // Mensaje del usuario con contexto inyectado
        String userMessageWithContext = """
                Contexto de los documentos:
                ---
                %s
                ---

                Pregunta: %s
                """.formatted(context, query);

        messages.add(UserMessage.from(userMessageWithContext));

        // ── 4. Llamar al LLM ──────────────────────────────────
        Response<AiMessage> response = chatModel.generate(messages);
        String answer = response.content().text();

        // ── 5. Guardar en historial ───────────────────────────
        // Guardamos el mensaje limpio (sin el contexto) para el historial
        conversationSession.addUserMessage(sessionId, query);
        conversationSession.addAssistantMessage(sessionId, answer);

        // Fuentes para mostrar en el frontend
        List<String> sources = extractSources(matches);

        if (response.tokenUsage() != null) {
            log.info("Respuesta generada para sesión={}, tokens usados={}",
                    sessionId, response.tokenUsage().totalTokenCount());
        } else {
            log.info("Respuesta generada para sesión={}", sessionId);
        }

        return new ChatResponseDto(answer, sources, sessionId);
    }

    private String buildContext(List<EmbeddingMatch<TextSegment>> matches) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < matches.size(); i++) {
            EmbeddingMatch<TextSegment> match = matches.get(i);
            TextSegment seg = match.embedded();
            var meta = seg.metadata();

            sb.append(String.format(
                    "[Fragmento %d | Archivo: %s | Página/Hoja: %s]%n",
                    i + 1,
                    meta.getString("file_name"),
                    meta.containsKey("page")
                            ? meta.getString("page")
                            : meta.getString("sheet")));
            sb.append(seg.text()).append("\n\n");
        }
        return sb.toString();
    }

    private List<String> extractSources(List<EmbeddingMatch<TextSegment>> matches) {
        return matches.stream()
                .map(m -> {
                    var meta = m.embedded().metadata();
                    String fileName = meta.getString("file_name");
                    return meta.containsKey("page")
                            ? fileName + " (pág. " + meta.getString("page") + ")"
                            : fileName + " (hoja: " + meta.getString("sheet") + ")";
                })
                .distinct()
                .toList();
    }

}
