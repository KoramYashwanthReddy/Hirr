package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final NotificationDeliveryService deliveryService;
    private final NotificationDigestService digestService;
    private final SseStreamTicketService sseStreamTicketService;
    private final SseConnectionRegistry sseConnectionRegistry;
    private final BrowserPushNotificationService browserPushNotificationService;
    private final com.hyrrapp.notification.explainability.NotificationExplainabilityService explainabilityService;
    private final com.hyrrapp.notification.feedback.NotificationFeedbackService feedbackService;

    private static final int MAX_PAGE_SIZE = 50;

    private Long resolveUserId(Authentication authentication, String headerUserId) {
        return resolvePrincipal(authentication).getId();
    }

    private NotificationPrincipal resolvePrincipal(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof NotificationPrincipal principal
                && principal.isEnabled() && principal.getId() != null && principal.getId() > 0) {
            return principal;
        }
        throw new org.springframework.security.access.AccessDeniedException("Authenticated user context is missing or invalid");
    }

    private Pageable createPageable(int page, int size, String sortDirection) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt").and(Sort.by(direction, "id")));
    }

    @GetMapping
    public ResponseEntity<?> getNotifications(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        NotificationPrincipal principal = resolvePrincipal(authentication);
        // Module 24 compatibility: preserve the legacy response shape for the caller's own email.
        if (email != null && !email.isBlank()) {
            List<NotificationEvent> events = deliveryService.getNotificationsByEmail(
                    email, principal, createPageable(page, size, sortDirection));
            return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", events));
        }

        Long userId = principal.getId();
        Pageable pageable = createPageable(page, size, sortDirection);

        NotificationStatus notificationStatus = null;
        if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status)) {
            try {
                notificationStatus = NotificationStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                log.warn("Invalid notification status filter '{}'; ignoring filter", status);
            }
        }

        PageResponse<NotificationResponse> response = notificationService.getNotifications(
                userId, notificationStatus, category, type, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", response));
    }

    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getUnreadNotifications(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<NotificationResponse> response = notificationService.getNotifications(
                userId, NotificationStatus.UNREAD, category, type, pageable
        );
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
        NotificationPrincipal principal = resolvePrincipal(authentication);
        // Module 24 compatibility: legacy events are updated only for their verified recipient.
        boolean legacyUpdated = deliveryService.markAsRead(id, principal);
        if (legacyUpdated) {
            return ResponseEntity.ok(ApiResponse.success("Notification marked as read", true));
        }

        NotificationResponse response = notificationService.markAsRead(id, principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", response));
    }

    @RequestMapping(value = "/{id}/unread", method = {RequestMethod.PATCH, RequestMethod.POST, RequestMethod.PUT})
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsUnread(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationResponse response = notificationService.markAsUnread(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification marked as unread", response));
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

    @GetMapping("/digests")
    public ResponseEntity<ApiResponse<PageResponse<NotificationDigestBatchResponse>>> getDigests(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
        PageResponse<NotificationDigestBatchResponse> response = digestService.getDigestBatches(userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Notification digests retrieved successfully", response));
    }

    @GetMapping("/digests/{id}")
    public ResponseEntity<ApiResponse<NotificationDigestBatchResponse>> getDigestById(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationDigestBatchResponse response = digestService.getDigestBatchById(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Notification digest retrieved successfully", response));
    }

    @PostMapping("/digests/trigger")
    public ResponseEntity<ApiResponse<NotificationDigestBatchResponse>> triggerDigest(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam(defaultValue = "DAILY") String frequency
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        NotificationDigestBatchResponse response = digestService.generateDigestForUser(
                userId, frequency, null, null, java.util.UUID.randomUUID().toString()
        );
        return ResponseEntity.ok(ApiResponse.success("Notification digest processed successfully", response));
    }

    // ==========================================
    // Module 25: Real-Time SSE & Browser Push
    // ==========================================

    @PostMapping("/stream-ticket")
    public ResponseEntity<ApiResponse<StreamTicketResponse>> createStreamTicket(
            Authentication authentication
    ) {
        if (authentication == null || !(authentication.getPrincipal() instanceof NotificationPrincipal principal)) {
            throw new org.springframework.security.access.AccessDeniedException("Authentication is required to obtain an SSE stream ticket");
        }
        String ticket = sseStreamTicketService.generateTicket(principal);
        StreamTicketResponse response = StreamTicketResponse.builder()
                .ticket(ticket)
                .expiresInSeconds(sseStreamTicketService.getTicketValiditySeconds())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Stream ticket generated successfully", response));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter getNotificationStream(
            @RequestParam(required = false) String ticket,
            @RequestHeader(value = "Last-Event-ID", required = false) String lastEventId,
            Authentication authentication
    ) {
        Long userId = null;
        Long tenantId = null;

        if (ticket != null && !ticket.isBlank()) {
            SseStreamTicketService.StreamTicket streamTicket = sseStreamTicketService.consumeTicket(ticket.trim());
            if (streamTicket == null) {
                throw new org.springframework.security.authentication.BadCredentialsException("Invalid, expired, or previously used stream ticket");
            }
            userId = streamTicket.getUserId();
            tenantId = streamTicket.getTenantId();
        } else if (authentication != null && authentication.getPrincipal() instanceof NotificationPrincipal principal) {
            userId = principal.getId();
            tenantId = principal.getCompanyId();
        }

        if (userId == null) {
            throw new org.springframework.security.authentication.BadCredentialsException("Valid authentication or stream ticket is required to connect to notification stream");
        }

        return sseConnectionRegistry.registerConnection(userId, tenantId, lastEventId);
    }

    @GetMapping("/push/vapid-public-key")
    public ResponseEntity<ApiResponse<VapidPublicKeyResponse>> getVapidPublicKey() {
        return ResponseEntity.ok(ApiResponse.success("VAPID public key retrieved successfully", browserPushNotificationService.getVapidPublicKey()));
    }

    @PostMapping("/push/subscribe")
    public ResponseEntity<ApiResponse<PushSubscriptionResponse>> subscribePush(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @Valid @RequestBody PushSubscriptionRequest request
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Long tenantId = InternalTenantContext.getCompanyId();
        PushSubscriptionResponse response = browserPushNotificationService.registerSubscription(userId, tenantId, request);
        return ResponseEntity.ok(ApiResponse.success("Push subscription registered successfully", response));
    }

    @DeleteMapping("/push/unsubscribe")
    public ResponseEntity<ApiResponse<Void>> unsubscribePush(
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId,
            @RequestParam String endpoint
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        browserPushNotificationService.unsubscribe(userId, endpoint);
        return ResponseEntity.ok(ApiResponse.success("Push subscription removed successfully", null));
    }

    @GetMapping("/realtime/metrics")
    public ResponseEntity<ApiResponse<SseMetricsResponse>> getRealtimeMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Realtime metrics retrieved successfully", sseConnectionRegistry.getMetrics()));
    }

    @GetMapping("/{id}/explanation")
    public ResponseEntity<ApiResponse<com.hyrrapp.notification.explainability.NotificationExplanationResponse>> getExplanation(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Long tenantId = InternalTenantContext.getCompanyId();
        var response = explainabilityService.getExplanationForRecipient(id, userId, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Notification explanation retrieved successfully", response));
    }

    @PostMapping("/{id}/feedback")
    public ResponseEntity<ApiResponse<com.hyrrapp.notification.feedback.NotificationFeedbackResponse>> submitFeedback(
            @PathVariable Long id,
            @Valid @RequestBody com.hyrrapp.notification.feedback.SubmitFeedbackRequest request,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Long tenantId = InternalTenantContext.getCompanyId();
        var response = feedbackService.submitFeedback(id, userId, tenantId, request);
        return ResponseEntity.ok(ApiResponse.success("Notification feedback submitted successfully", response));
    }

    @GetMapping("/{id}/feedback")
    public ResponseEntity<ApiResponse<com.hyrrapp.notification.feedback.NotificationFeedbackResponse>> getFeedback(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "X-User-Id", required = false) String headerUserId
    ) {
        Long userId = resolveUserId(authentication, headerUserId);
        Long tenantId = InternalTenantContext.getCompanyId();
        var response = feedbackService.getFeedbackForNotification(id, userId, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Notification feedback retrieved successfully", response));
    }
}
