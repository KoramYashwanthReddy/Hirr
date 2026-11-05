package com.hyrrapp.notification.feedback;

import com.hyrrapp.common.api.PageResponse;
import org.springframework.data.domain.Pageable;

public interface NotificationFeedbackService {

    NotificationFeedbackResponse submitFeedback(Long notificationId, Long userId, Long tenantId, SubmitFeedbackRequest request);

    NotificationFeedbackResponse getFeedbackForNotification(Long notificationId, Long userId, Long tenantId);

    PageResponse<NotificationFeedbackResponse> getTenantFeedback(Long tenantId, FeedbackType feedbackType, Pageable pageable);
}

