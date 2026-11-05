package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Module 17: Input context for NotificationPolicyService evaluation and dry-run preview.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PolicyEvaluationRequest {

    @NotNull(message = "User ID is required for policy evaluation")
    private Long userId;

    private Long tenantId;

    private Long callerTenantId;

    @NotNull(message = "Notification type is required for policy evaluation")
    private NotificationType notificationType;

    @Builder.Default
    private Integer eventVersion = 1;

    private String producerService;

    private String recipientRole;

    @Builder.Default
    private Boolean recipientAccountActive = Boolean.TRUE;

    private NotificationPriority requestedPriority;

    private List<String> requestedChannels;

    private LocalDateTime evaluationTime;

    private String correlationId;

    /**
     * Optional proposed policy definition used only during dry-run preview (/preview).
     */
    private NotificationPolicyRequest proposedPolicy;
}

