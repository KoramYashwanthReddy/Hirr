package com.hyrrapp.modules.referral.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.referral.notification.service.ReferralNotificationDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST Controller for User Referral and Hirr Credits Notification Management (Module 94).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/notifications")
@RequiredArgsConstructor
public class ReferralNotificationController {

    private final ReferralNotificationDeliveryService notificationDeliveryService;
    private final UserRepository userRepository;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> getReferralNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
    ) {
        Long userId = resolveUserId(authentication);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, 50);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<NotificationResponse> result = notificationDeliveryService.getUserReferralNotifications(userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Referral notifications retrieved successfully", PageResponse.of(result)));
    }

    @GetMapping("/unread-count")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUnreadCount(Authentication authentication) {
        Long userId = resolveUserId(authentication);
        long count = notificationDeliveryService.getUnreadReferralNotificationCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread referral notification count retrieved", Map.of("unreadCount", count)));
    }

    @PutMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Long userId = resolveUserId(authentication);
        NotificationResponse updated = notificationDeliveryService.markReferralNotificationAsRead(id, userId);
        return ResponseEntity.ok(ApiResponse.success("Referral notification marked as read", updated));
    }

    @PutMapping("/read-all")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> markAllAsRead(Authentication authentication) {
        Long userId = resolveUserId(authentication);
        int updatedCount = notificationDeliveryService.markAllReferralNotificationsAsRead(userId);
        return ResponseEntity.ok(ApiResponse.success("All referral notifications marked as read", Map.of("updatedCount", updatedCount)));
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResourceNotFoundException("Authenticated user not found");
        }
        User user = userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", authentication.getName()));
        return user.getId();
    }
}

