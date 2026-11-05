package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationPolicy;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyLifecycleStatus;
import com.hyrrapp.notification.entity.PolicyScopeType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationPolicyResponse {

    private Long id;
    private String policyKey;
    private String name;
    private String description;
    private PolicyScopeType scopeType;
    private Long tenantId;
    private CommunicationPurpose targetPurpose;
    private NotificationType targetNotificationType;
    private Integer precedence;
    private PolicyLifecycleStatus status;
    private Integer activeVersionNumber;
    private Integer latestVersionNumber;
    private PolicyDecisionOutcome actionOutcome;
    private NotificationPriority assignedPriority;
    private NotificationPriority minPriority;
    private NotificationPriority maxPriority;
    private List<String> allowedChannels;
    private List<String> eligibleRecipientCategories;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private String createdBy;
    private String updatedBy;
    private String activatedBy;
    private LocalDateTime activatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long lockVersion;

    public static NotificationPolicyResponse fromEntity(NotificationPolicy entity) {
        if (entity == null) return null;
        return NotificationPolicyResponse.builder()
                .id(entity.getId())
                .policyKey(entity.getPolicyKey())
                .name(entity.getName())
                .description(entity.getDescription())
                .scopeType(entity.getScopeType())
                .tenantId(entity.getTenantId())
                .targetPurpose(entity.getTargetPurpose())
                .targetNotificationType(entity.getTargetNotificationType())
                .precedence(entity.getPrecedence())
                .status(entity.getStatus())
                .activeVersionNumber(entity.getActiveVersionNumber())
                .latestVersionNumber(entity.getLatestVersionNumber())
                .actionOutcome(entity.getActionOutcome())
                .assignedPriority(entity.getAssignedPriority())
                .minPriority(entity.getMinPriority())
                .maxPriority(entity.getMaxPriority())
                .allowedChannels(splitCsv(entity.getAllowedChannelsCsv()))
                .eligibleRecipientCategories(splitCsv(entity.getEligibleRecipientCategoriesCsv()))
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .activatedBy(entity.getActivatedBy())
                .activatedAt(entity.getActivatedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .lockVersion(entity.getLockVersion())
                .build();
    }

    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}

