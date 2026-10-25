package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.NotificationDeliveryService;
import com.hyrrapp.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationDeliveryService deliveryService;

    private static final int MAX_PAGE_SIZE = 50;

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

    private Pageable createPageable(int page, int size, String sortDirection) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt"));
    }

    @GetMapping
    public ResponseEntity<?> getNotifications(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        // Module 24 compatibility: if legacy email param is provided
        if (email != null && !email.isBlank()) {
            List<NotificationEvent> events = deliveryService.getNotificationsByEmail(email);
            Long callerTenant = InternalTenantContext.getCompanyId();
            if (callerTenant != null) {
                events = events.stream()
                        .filter(n -> n.getTenantId() == null || n.getTenantId().equals(callerTenant))
                        .toList();
            }
            return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", events));
        }

        Long userId = resolveUserId(authentication, headerUserId);
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<NotificationResponse> response = notificationService.getNotifications(userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", response));
    }

    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getUnreadNotifications(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<NotificationResponse> response = notificationService.getUnreadNotifications(userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Unread notifications retrieved successfully", response));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<UnreadNotificationCountResponse>> getUnreadCount(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        UnreadNotificationCountResponse response = notificationService.getUnreadCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread notification count retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<NotificationResponse>> getNotificationById(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationResponse response = notificationService.getNotificationById(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification retrieved successfully", response));
    }

    @RequestMapping(value = "/{id}/read", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationResponse response = notificationService.markAsRead(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", response));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<?> markAsReadPut(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        // Module 24 compatibility: if legacy event ID
        boolean legacyUpdated = deliveryService.markAsRead(id);
        if (legacyUpdated) {
            return ResponseEntity.ok(ApiResponse.success("Notification marked as read", true));
        }

        Long userId = resolveUserId(authentication, headerUserId);
        NotificationResponse response = notificationService.markAsRead(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", response));
    }

    @RequestMapping(value = "/read-all", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<ApiResponse<Map<String, Object>>> markAllAsRead(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        int updatedCount = notificationService.markAllAsRead(userId);
        return ResponseEntity.ok(ApiResponse.success("All notifications marked as read", Map.of("markedCount", updatedCount)));
    }

    @RequestMapping(value = "/{id}/dismiss", method = {RequestMethod.POST, RequestMethod.DELETE})
    public ResponseEntity<ApiResponse<Void>> dismissNotification(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        notificationService.deleteNotification(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification dismissed successfully", null));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteNotification(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        notificationService.deleteNotification(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification deleted successfully", null));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> getPreferences(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationPreferenceResponse response = notificationService.getPreferences(userId);
        return ResponseEntity.ok(ApiResponse.success("Notification preferences retrieved successfully", response));
    }

    @PutMapping("/preferences")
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
