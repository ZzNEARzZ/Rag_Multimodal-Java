package com.multimodal.jhon.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;

/**
 * Gestiona el historial de mensajes por sesión de chat.
 * Singleton con mapa de sesiones en memoria (fase 1).
 *
 * Thread-safety: ConcurrentHashMap para el mapa de sesiones,
 * y listas sincronizadas para los mensajes individuales.
 */
@Component
public class ConversationSession {

    // Límite máximo de sesiones activas para evitar memory leaks
    private static final int MAX_SESSIONS = 1000;

    // sessionId → lista de mensajes (usuario y asistente)
    private final Map<String, List<ChatMessage>> sessions = new ConcurrentHashMap<>();

    public void addUserMessage(String sessionId, String content) {
        getOrCreate(sessionId).add(UserMessage.from(content));
    }

    public void addAssistantMessage(String sessionId, String content) {
        getOrCreate(sessionId).add(AiMessage.from(content));
    }

    public List<ChatMessage> getHistory(String sessionId) {
        synchronized (getOrCreate(sessionId)) {
            return Collections.unmodifiableList(new ArrayList<>(getOrCreate(sessionId)));
        }
    }

    public void clearSession(String sessionId) {
        sessions.remove(sessionId);
    }

    /**
     * Devuelve true si existe una sesión con el ID dado.
     */
    public boolean hasSession(String sessionId) {
        return sessions.containsKey(sessionId);
    }

    /**
     * Número de sesiones activas (útil para monitoreo).
     */
    public int activeSessionCount() {
        return sessions.size();
    }

    private List<ChatMessage> getOrCreate(String sessionId) {
        return sessions.computeIfAbsent(sessionId, k -> {
            if (sessions.size() >= MAX_SESSIONS) {
                throw new IllegalStateException(
                        "Límite de sesiones alcanzado (" + MAX_SESSIONS + "). "
                                + "Limpia sesiones inactivas antes de crear nuevas.");
            }
            return Collections.synchronizedList(new ArrayList<>());
        });
    }

    /**
     * Limita el historial para no exceder ventana de contexto del LLM.
     * Devuelve una copia defensiva segura para uso concurrente.
     */
    public List<ChatMessage> getRecentHistory(String sessionId, int maxMessages) {
        List<ChatMessage> all = getOrCreate(sessionId);
        synchronized (all) {
            int from = Math.max(0, all.size() - maxMessages);
            return new ArrayList<>(all.subList(from, all.size()));
        }
    }

}
