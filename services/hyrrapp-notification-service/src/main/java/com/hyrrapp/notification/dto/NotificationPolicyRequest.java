package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyScopeType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class NotificationPolicyRequest {

    @NotBlank(message = "Policy key is required")
    @Size(max = 100, message = "Policy key must not exceed 100 characters")
    @Pattern(regexp = "^[A-Z0-9_\\-]+$", message = "Policy key must contain only uppercase letters, digits, underscores, or hyphens")
    private String policyKey;

    @NotBlank(message = "Policy name is required")
    @Size(max = 200, message = "Policy name must not exceed 200 characters")
    private String name;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Policy scope type is required")
    private PolicyScopeType scopeType;

    private Long tenantId;

    private CommunicationPurpose targetPurpose;

    private NotificationType targetNotificationType;

    @NotNull(message = "Precedence is required")
    @Min(value = 1, message = "Precedence must be at least 1")
    @Max(value = 1000, message = "Precedence must not exceed 1000")
    @Builder.Default
    private Integer precedence = 100;

    @NotNull(message = "Action outcome is required")
    @Builder.Default
    private PolicyDecisionOutcome actionOutcome = PolicyDecisionOutcome.ALLOW;

    @NotNull(message = "Assigned priority is required")
    @Builder.Default
    private NotificationPriority assignedPriority = NotificationPriority.NORMAL;

    private NotificationPriority minPriority;

    private NotificationPriority maxPriority;

    private List<String> allowedChannels;

    private List<String> eligibleRecipientCategories;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveUntil;

    @Size(max = 500, message = "Change reason must not exceed 500 characters")
    private String changeReason;

    private Long expectedLockVersion;
}

