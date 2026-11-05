package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationPolicyVersion;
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
public class NotificationPolicyVersionResponse {

    private Long id;
    private Long policyId;
    private String policyKey;
    private Integer versionNumber;
    private PolicyLifecycleStatus status;
    private String name;
    private String description;
    private PolicyScopeType scopeType;
    private Long tenantId;
    private CommunicationPurpose targetPurpose;
    private NotificationType targetNotificationType;
    private Integer precedence;
    private PolicyDecisionOutcome actionOutcome;
    private NotificationPriority assignedPriority;
    private NotificationPriority minPriority;
    private NotificationPriority maxPriority;
    private List<String> allowedChannels;
    private List<String> eligibleRecipientCategories;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private String changeReason;
    private Integer restoredFromVersion;
    private String actorId;
    private String actorRole;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;

    public static NotificationPolicyVersionResponse fromEntity(NotificationPolicyVersion entity) {
        if (entity == null) return null;
        return NotificationPolicyVersionResponse.builder()
                .id(entity.getId())
                .policyId(entity.getPolicyId())
                .policyKey(entity.getPolicyKey())
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .name(entity.getName())
                .description(entity.getDescription())
                .scopeType(entity.getScopeType())
                .tenantId(entity.getTenantId())
                .targetPurpose(entity.getTargetPurpose())
                .targetNotificationType(entity.getTargetNotificationType())
                .precedence(entity.getPrecedence())
                .actionOutcome(entity.getActionOutcome())
                .assignedPriority(entity.getAssignedPriority())
                .minPriority(entity.getMinPriority())
                .maxPriority(entity.getMaxPriority())
                .allowedChannels(splitCsv(entity.getAllowedChannelsCsv()))
                .eligibleRecipientCategories(splitCsv(entity.getEligibleRecipientCategoriesCsv()))
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .changeReason(entity.getChangeReason())
                .restoredFromVersion(entity.getRestoredFromVersion())
                .actorId(entity.getActorId())
                .actorRole(entity.getActorRole())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .activatedAt(entity.getActivatedAt())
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

