package com.hyrrapp.messaging.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.messaging.dto.ConversationParticipantDto;
import com.hyrrapp.messaging.dto.ConversationResponse;
import com.hyrrapp.messaging.dto.CreateConversationRequest;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.ConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/conversations", "/api/conversations"})
@RequiredArgsConstructor
public class ConversationController {

    private final ConversationService conversationService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ConversationResponse>>> getConversations(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        validateAuth(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        PageResponse<ConversationResponse> response = conversationService.getUserConversations(
                principal.getId(), unreadOnly, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Conversations retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ConversationResponse>> getConversation(
            @PathVariable Long id,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        ConversationResponse response = conversationService.getConversation(id, principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Conversation retrieved successfully", response));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ConversationResponse>> createConversation(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @Valid @RequestBody CreateConversationRequest request
    ) {
        validateAuth(principal);
        ConversationResponse response = conversationService.createConversation(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Conversation created successfully", response));
    }

    @PostMapping("/direct/{recipientId}")
    public ResponseEntity<ApiResponse<ConversationResponse>> getOrCreateDirectConversation(
            @PathVariable Long recipientId,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        ConversationResponse response = conversationService.getOrCreateDirectConversation(principal.getId(), recipientId);
        return ResponseEntity.ok(ApiResponse.success("Direct conversation resolved successfully", response));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markConversationAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        conversationService.markConversationAsRead(id, principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Conversation marked as read", null));
    }

    @GetMapping("/{id}/participants")
    public ResponseEntity<ApiResponse<List<ConversationParticipantDto>>> getParticipants(
            @PathVariable Long id,
            @AuthenticationPrincipal MessagingPrincipal principal
    ) {
        validateAuth(principal);
        List<ConversationParticipantDto> participants = conversationService.getParticipants(id, principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Conversation participants retrieved successfully", participants));
    }

    private void validateAuth(MessagingPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to access conversations");
        }
    }
}
