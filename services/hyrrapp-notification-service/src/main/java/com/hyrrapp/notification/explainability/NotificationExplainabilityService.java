package com.hyrrapp.notification.explainability;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.notification.decision.NotificationDecisionAudit;
import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.decision.NotificationDecisionResult;
import org.springframework.data.domain.Pageable;

public interface NotificationExplainabilityService {

    NotificationDecisionAudit recordDecisionAudit(
            NotificationDecisionResult decision,
            Long notificationId,
            Long tenantId,
            Long userId,
            String eventType);

    void linkDecisionToNotification(String decisionId, Long notificationId);

    NotificationExplanationResponse getExplanationForRecipient(Long notificationId, Long userId, Long tenantId);

    AdminDecisionExplanationResponse getAdminDecisionExplanation(String decisionId, Long callerTenantId, boolean isSuperAdmin);

    PageResponse<AdminDecisionExplanationResponse> searchDecisionAudits(
            Long tenantId, Long userId, NotificationDecisionOutcome outcome, String eventType, Pageable pageable);
}

