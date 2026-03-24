package com.multimodal.jhon.chat;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final RagService ragService;
    private final ConversationSession conversationSession;

    /**
     * POST /api/v1/chat
     * {
     *   "message": "¿Cuánto fue la venta del Q3?",
     *   "documentIds": ["uuid1", "uuid2"],
     *   "sessionId": "opcional-si-no-se-pasa-se-genera"
     * }
     */
    @PostMapping
    public ResponseEntity<ChatResponseDto> chat(
            @RequestBody @Valid ChatRequestDto request,
            @AuthenticationPrincipal UserDetails userDetails) {

        log.info("Chat request de usuario={}, sesión={}",
                userDetails.getUsername(), request.sessionId());

        // Si no viene sessionId, generamos uno nuevo
        ChatRequestDto resolvedRequest = request.sessionId() == null
                ? request.withSessionId(UUID.randomUUID().toString())
                : request;

        ChatResponseDto response = ragService.chat(resolvedRequest);
        return ResponseEntity.ok(response);
    }

    /**
     * DELETE /api/v1/chat/session/{sessionId}
     * Limpia el historial de una sesión de chat.
     */
    @DeleteMapping("/session/{sessionId}")
    public ResponseEntity<Void> clearSession(
            @PathVariable String sessionId,
            @AuthenticationPrincipal UserDetails userDetails) {

        log.info("Limpieza de sesión={} por usuario={}",
                sessionId, userDetails.getUsername());

        conversationSession.clearSession(sessionId);
        return ResponseEntity.noContent().build();
    }

}
