package com.hyrrapp.messaging.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.messaging.dto.ConversationResponse;
import com.hyrrapp.messaging.dto.MessageResponse;
import com.hyrrapp.messaging.dto.SendMessageRequest;
import com.hyrrapp.messaging.dto.UnreadCountResponse;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.ConversationService;
import com.hyrrapp.messaging.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/v1/messaging")
@RequiredArgsConstructor
public class MessagingInternalController {

    private final MessageService messageService;
    private final ConversationService conversationService;

    @GetMapping("/unread-count")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<UnreadCountResponse>> getInternalUnreadCount(@RequestParam Long userId) {
        UnreadCountResponse response = messageService.getUnreadCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread count resolved", response));
    }

    @PostMapping("/conversations/{conversationId}/system-message")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<MessageResponse>> sendInternalSystemMessage(
            @PathVariable Long conversationId,
            @RequestBody SendMessageRequest request
    ) {
        MessagingPrincipal systemPrincipal = MessagingPrincipal.of(0L, "system@hyrrapp.internal", "INTERNAL_SERVICE", null);
        MessageResponse response = messageService.sendMessage(conversationId, systemPrincipal, request);
        return ResponseEntity.ok(ApiResponse.success("System message dispatched", response));
    }

    @GetMapping("/conversations/direct")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<ConversationResponse>> getOrCreateDirectConversation(
            @RequestParam Long user1Id,
            @RequestParam Long user2Id
    ) {
        ConversationResponse response = conversationService.getOrCreateDirectConversation(user1Id, user2Id);
        return ResponseEntity.ok(ApiResponse.success("Direct conversation resolved", response));
    }
}
