package com.hyrrapp.modules.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping({"/api/notifications", "/api/v1/notifications"})
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    private static final java.util.concurrent.ConcurrentHashMap<String, StreamTicket> ticketStore = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.List<org.springframework.web.servlet.mvc.method.annotation.SseEmitter>> activeEmitters = new java.util.concurrent.ConcurrentHashMap<>();

    private record StreamTicket(String username, long expiresAt) {
        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    private static final int MAX_PAGE_SIZE = 50;

    private Pageable createPageable(int page, int size, String sortDirection) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getNotifications(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<NotificationResponse> response = notificationService.getNotifications(userDetails.getUsername(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", response));
    }

    @GetMapping("/unread")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getUnreadNotifications(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<NotificationResponse> response = notificationService.getUnreadNotifications(userDetails.getUsername(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Unread notifications retrieved successfully", response));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<UnreadNotificationCountResponse>> getUnreadCount(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        UnreadNotificationCountResponse response = notificationService.getUnreadCount(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Unread notification count retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<NotificationResponse>> getNotificationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        NotificationResponse response = notificationService.getNotificationById(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification retrieved successfully", response));
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/{id}/read", method = {org.springframework.web.bind.annotation.RequestMethod.PATCH, org.springframework.web.bind.annotation.RequestMethod.POST})
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        NotificationResponse response = notificationService.markAsRead(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", response));
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/{id}/unread", method = {org.springframework.web.bind.annotation.RequestMethod.PATCH, org.springframework.web.bind.annotation.RequestMethod.POST, org.springframework.web.bind.annotation.RequestMethod.PUT})
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsUnread(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        NotificationResponse response = notificationService.markAsUnread(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification marked as unread", response));
    }

    @org.springframework.web.bind.annotation.PostMapping("/stream-ticket")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createStreamTicket(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        String ticket = "monolith-ticket-" + UUID.randomUUID();
        String username = userDetails != null ? userDetails.getUsername() : "candidate";
        ticketStore.put(ticket, new StreamTicket(username, System.currentTimeMillis() + 300_000L));
        return ResponseEntity.ok(ApiResponse.success("Stream ticket generated successfully", Map.of(
                "ticket", ticket,
                "expiresInSeconds", 300
        )));
    }

    @GetMapping(value = "/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public org.springframework.web.servlet.mvc.method.annotation.SseEmitter getNotificationStream(
            @RequestParam(required = false) String ticket,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        String username = userDetails != null ? userDetails.getUsername() : null;
        if (username == null && ticket != null && !ticket.isBlank()) {
            StreamTicket st = ticketStore.remove(ticket.trim());
            if (st != null && !st.isExpired()) {
                username = st.username();
            }
        }

        if (username == null) {
            throw new org.springframework.security.access.AccessDeniedException("Valid authentication or stream ticket is required to connect to notification stream");
        }

        org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter =
                new org.springframework.web.servlet.mvc.method.annotation.SseEmitter(180_000L);

        final String finalUser = username;
        activeEmitters.computeIfAbsent(finalUser, k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> removeEmitter(finalUser, emitter));
        emitter.onTimeout(() -> {
            removeEmitter(finalUser, emitter);
            emitter.complete();
        });
        emitter.onError(e -> removeEmitter(finalUser, emitter));

        try {
            emitter.send(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event()
                    .name("connected")
                    .data(Map.of("status", "connected", "username", finalUser, "timestamp", System.currentTimeMillis())));
        } catch (Exception ex) {
            emitter.completeWithError(ex);
        }

        return emitter;
    }

    private void removeEmitter(String username, org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter) {
        java.util.List<org.springframework.web.servlet.mvc.method.annotation.SseEmitter> list = activeEmitters.get(username);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                activeEmitters.remove(username);
            }
        }
    }

    @GetMapping("/push/vapid-public-key")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getVapidPublicKey() {
        return ResponseEntity.ok(ApiResponse.success("VAPID public key retrieved successfully", Map.of(
                "publicKey", ""
        )));
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/read-all", method = {org.springframework.web.bind.annotation.RequestMethod.PATCH, org.springframework.web.bind.annotation.RequestMethod.POST})
    public ResponseEntity<ApiResponse<Map<String, Object>>> markAllAsRead(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        int updatedCount = notificationService.markAllAsRead(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("All notifications marked as read", Map.of("markedCount", updatedCount)));
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/{id}/dismiss", method = {org.springframework.web.bind.annotation.RequestMethod.POST, org.springframework.web.bind.annotation.RequestMethod.DELETE})
    public ResponseEntity<ApiResponse<Void>> dismissNotification(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        notificationService.deleteNotification(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification dismissed successfully", null));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteNotification(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        notificationService.deleteNotification(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification deleted successfully", null));
    }

    @GetMapping("/preferences")
    public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> getPreferences(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        NotificationPreferenceResponse response = notificationService.getPreferences(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Notification preferences retrieved successfully", response));
    }

    @org.springframework.web.bind.annotation.RequestMapping(value = "/preferences", method = {org.springframework.web.bind.annotation.RequestMethod.PUT, org.springframework.web.bind.annotation.RequestMethod.PATCH})
    public ResponseEntity<ApiResponse<NotificationPreferenceResponse>> updatePreferences(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody UpdateNotificationPreferenceRequest request
    ) {
        NotificationPreferenceResponse response = notificationService.updatePreferences(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success("Notification preferences updated successfully", response));
    }
}
