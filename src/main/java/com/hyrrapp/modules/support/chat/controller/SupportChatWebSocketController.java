package com.hyrrapp.modules.support.chat.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.chat.dto.ChatMessageDto;
import com.hyrrapp.modules.support.chat.dto.SendChatMessageRequest;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@Slf4j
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
            log.warn("WebSocket chat message rejected: unauthenticated sender for session {}", sessionId);
            return;
        }

        Long userId = 2L;
        String email = principal.getName();
        String name = "User";
        String role = "ROLE_USER";
        String senderType = "CUSTOMER";

        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal up) {
            userId = up.getId();
            email = up.getEmail();
            name = up.getFirstName() != null ? up.getFirstName() + (up.getLastName() != null ? " " + up.getLastName() : "") : "User";
            if (auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()) {
                role = auth.getAuthorities().iterator().next().getAuthority();
                if (role.startsWith("ROLE_SUPPORT_") || role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN")) {
                    senderType = "AGENT";
                }
            }
        }

        chatService.postMessage(sessionId, request, userId, email, name, role, senderType);
    }
}
