package com.hyrrapp.notification.feedback;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationFeedbackServiceImpl implements NotificationFeedbackService {

    private final NotificationFeedbackRepository feedbackRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    @Override
    @Transactional
    public NotificationFeedbackResponse submitFeedback(Long notificationId, Long userId, Long tenantId, SubmitFeedbackRequest request) {
        if (notificationId == null || userId == null || request == null || request.getFeedbackType() == null) {
            throw new IllegalArgumentException("notificationId, userId, and feedbackType are required");
        }

        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        // Enforce recipient ownership
        if (!notification.getUserId().equals(userId)) {
            log.warn("Access denied: User {} attempted to submit feedback for notification {} owned by user {}",
                    userId, notificationId, notification.getUserId());
            throw new AccessDeniedException("You are not authorized to submit feedback for this notification");
        }

        // Enforce tenant boundary
        if (tenantId != null && notification.getTenantId() != null && !tenantId.equals(notification.getTenantId())) {
            log.warn("Access denied: Tenant {} attempted feedback for notification in tenant {}",
                    tenantId, notification.getTenantId());
            throw new AccessDeniedException("Tenant isolation violation: feedback cannot cross tenant boundary");
        }

        String sanitizedComment = null;
        if (request.getComment() != null && !request.getComment().isBlank()) {
            String raw = request.getComment().trim();
            if (raw.length() > 500) {
                raw = raw.substring(0, 500);
            }
            if (consentPolicyEvaluator != null) {
                String cleaned = consentPolicyEvaluator.sanitizeSensitiveContent(raw);
                sanitizedComment = (cleaned != null && !cleaned.isBlank()) ? cleaned : raw;
            } else {
                sanitizedComment = raw;
            }
        }

        NotificationFeedback feedback = feedbackRepository.findByNotificationIdAndUserId(notificationId, userId)
                .orElse(null);

        if (feedback == null) {
            feedback = NotificationFeedback.builder()
                    .notificationId(notificationId)
                    .userId(userId)
                    .tenantId(notification.getTenantId())
                    .feedbackType(request.getFeedbackType())
                    .comment(sanitizedComment)
                    .status(FeedbackStatus.SUBMITTED)
                    .correlationId(notification.getCorrelationId())
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            log.info("Submitted new feedback for notification ID {} by user ID {}: type={}",
                    notificationId, userId, request.getFeedbackType());
        } else {
            feedback.setFeedbackType(request.getFeedbackType());
            feedback.setComment(sanitizedComment);
            feedback.setStatus(FeedbackStatus.SUBMITTED);
            feedback.setUpdatedAt(LocalDateTime.now());
            log.info("Updated existing feedback for notification ID {} by user ID {}: type={}",
                    notificationId, userId, request.getFeedbackType());
        }

        NotificationFeedback saved = feedbackRepository.save(feedback);
        return NotificationFeedbackResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationFeedbackResponse getFeedbackForNotification(Long notificationId, Long userId, Long tenantId) {
        if (notificationId == null || userId == null) {
            throw new IllegalArgumentException("notificationId and userId are required");
        }

        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        if (!notification.getUserId().equals(userId)) {
            throw new AccessDeniedException("You are not authorized to view feedback for this notification");
        }

        if (tenantId != null && notification.getTenantId() != null && !tenantId.equals(notification.getTenantId())) {
            throw new AccessDeniedException("Tenant isolation violation");
        }

        return feedbackRepository.findByNotificationIdAndUserId(notificationId, userId)
                .map(NotificationFeedbackResponse::fromEntity)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationFeedbackResponse> getTenantFeedback(Long tenantId, FeedbackType feedbackType, Pageable pageable) {
        Page<NotificationFeedback> page = feedbackRepository.findTenantSafeFiltered(tenantId, feedbackType, pageable);
        return PageResponse.of(page, NotificationFeedbackResponse::fromEntity);
    }
}
