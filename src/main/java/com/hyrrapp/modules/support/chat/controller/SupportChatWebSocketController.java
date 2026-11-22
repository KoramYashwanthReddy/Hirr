package com.hyrrapp.modules.support.chat.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.chat.dto.ChatMessageDto;
import com.hyrrapp.modules.support.chat.dto.SendChatMessageRequest;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class SupportChatWebSocketController {

    private final SupportChatService chatService;

    public SupportChatWebSocketController(SupportChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * Handles real-time messages sent to /app/chat.send.{sessionId}
     */
    @MessageMapping("/chat.send.{sessionId}")
    public void handleChatMessage(
            @DestinationVariable String sessionId,
            @Payload SendChatMessageRequest request,
            Principal principal) {

        if (principal == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "An authenticated persisted user is required to send a chat message");
        }

        if (!(principal instanceof Authentication auth)
                || !(auth.getPrincipal() instanceof UserPrincipal up)
                || up.getId() == null || up.getEmail() == null || up.getEmail().isBlank()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Authenticated chat sender has no persisted user identity");
        }

        Long userId = up.getId();
        String email = up.getEmail();
        String name = up.getFirstName() != null ? up.getFirstName() + (up.getLastName() != null ? " " + up.getLastName() : "") : "User";
        String role = auth.getAuthorities() == null ? "ROLE_USER" : auth.getAuthorities().stream()
                .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                .filter(value -> value.startsWith("ROLE_SUPPORT_") || "ROLE_ADMIN".equals(value) || "ROLE_SUPER_ADMIN".equals(value))
                .findFirst().orElse("ROLE_USER");
        String senderType = role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN")
                ? "AGENT" : "CUSTOMER";

        chatService.postMessage(sessionId, request, userId, email, name, role, senderType);
    }
}
