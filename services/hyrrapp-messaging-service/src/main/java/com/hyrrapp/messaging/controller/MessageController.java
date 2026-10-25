package com.hyrrapp.messaging.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.messaging.dto.MessageResponse;
import com.hyrrapp.messaging.dto.SendMessageRequest;
import com.hyrrapp.messaging.dto.UnreadCountResponse;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @GetMapping({"/api/v1/conversations/{conversationId}/messages", "/api/conversations/{conversationId}/messages"})
    public ResponseEntity<ApiResponse<PageResponse<MessageResponse>>> getMessages(
            @PathVariable Long conversationId,
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        validateAuth(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        PageResponse<MessageResponse> response = messageService.getConversationMessages(conversationId, principal.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Messages retrieved successfully", response));
    }

    @PostMapping({"/api/v1/conversations/{conversationId}/messages", "/api/conversations/{conversationId}/messages"})
    public ResponseEntity<ApiResponse<MessageResponse>> sendMessage(
            @PathVariable Long conversationId,
            @AuthenticationPrincipal MessagingPrincipal principal,
            @Valid @RequestBody SendMessageRequest request
    ) {
        validateAuth(principal);
        MessageResponse response = messageService.sendMessage(conversationId, principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Message sent successfully", response));
    }

    @PatchMapping({"/api/v1/conversations/{conversationId}/messages/{messageId}", "/api/conversations/{conversationId}/messages/{messageId}"})
    public ResponseEntity<ApiResponse<MessageResponse>> editMessage(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestBody Map<String, String> payload
    ) {
        validateAuth(principal);
        String newContent = payload.get("content");
        MessageResponse response = messageService.editMessage(conversationId, messageId, principal, newContent);
        return ResponseEntity.ok(ApiResponse.success("Message edited successfully", response));
    }

    @DeleteMapping({"/api/v1/conversations/{conversationId}/messages/{messageId}", "/api/conversations/{conversationId}/messages/{messageId}"})
    public ResponseEntity<ApiResponse<Void>> deleteMessage(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        messageService.deleteMessage(conversationId, messageId, principal);
        return ResponseEntity.ok(ApiResponse.success("Message deleted successfully", null));
    }

    @PostMapping({"/api/v1/conversations/{conversationId}/messages/{messageId}/read", "/api/conversations/{conversationId}/messages/{messageId}/read"})
    public ResponseEntity<ApiResponse<Void>> markMessageRead(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        messageService.markMessageRead(conversationId, messageId, principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Message marked as read", null));
    }

    @GetMapping({"/api/v1/conversations/{conversationId}/messages/search", "/api/conversations/{conversationId}/messages/search"})
    public ResponseEntity<ApiResponse<PageResponse<MessageResponse>>> searchMessages(
            @PathVariable Long conversationId,
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        validateAuth(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        PageResponse<MessageResponse> response = messageService.searchMessages(conversationId, principal.getId(), query, pageable);
        return ResponseEntity.ok(ApiResponse.success("Search results retrieved", response));
    }

    @GetMapping({"/api/v1/messages/unread-count", "/api/messages/unread-count"})
    public ResponseEntity<ApiResponse<UnreadCountResponse>> getUnreadCount(
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        UnreadCountResponse response = messageService.getUnreadCount(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Unread count retrieved", response));
    }

    private void validateAuth(MessagingPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform messaging operations");
        }
    }
}
