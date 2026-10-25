package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/notification-preferences", "/api/v1/notification-preferences"})
@RequiredArgsConstructor
public class NotificationPreferenceController {

    private final NotificationService notificationService;

    private Long resolveUserId(Authentication authentication, String headerUserId) {
        if (authentication != null && authentication.getPrincipal() instanceof NotificationPrincipal principal) {
            if (principal.getId() != null) {
                return principal.getId();
            }
        }
        if (headerUserId != null && !headerUserId.isBlank()) {
            try {
                return Long.parseLong(headerUserId.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        throw new org.springframework.security.access.AccessDeniedException("Authenticated user context is missing or invalid");
    }

    @GetMapping
    public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> getPreferences(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationPreferenceResponse response = notificationService.getPreferences(userId);
        return ResponseEntity.ok(ApiResponse.success("Notification preferences retrieved successfully", response));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> updatePreferences(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @Valid @RequestBody UpdateNotificationPreferenceRequest request
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationPreferenceResponse response = notificationService.updatePreferences(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Notification preferences updated successfully", response));
    }
}
