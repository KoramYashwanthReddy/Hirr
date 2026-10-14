package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAuditDetailResponse {

    private Long id;
    private String eventId;
    private AuditCategory category;
    private String action;
    private AuditResourceType resourceType;
    private String resourceId;
    private String featureKey;
    private String environmentKey;
    private Long companyId;
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private String ipAddress;
    private String correlationId;
    private AuditOutcome outcome;
    private String reasonCode;
    private String changeSummary;
    private String beforeState;
    private String afterState;
    private String diffSummary;
    private String previousHash;
    private String recordHash;
    private boolean hashVerified;
    private Instant timestamp;

    public static FeatureAuditDetailResponse fromEntity(FeatureAuditLog log, boolean hashVerified) {
        if (log == null) return null;

        return FeatureAuditDetailResponse.builder()
                .id(log.getId())
                .eventId(log.getEventId())
                .category(log.getCategory())
                .action(log.getAction())
                .resourceType(log.getResourceType())
                .resourceId(log.getResourceId())
                .featureKey(log.getFeatureKey())
                .environmentKey(log.getEnvironmentKey())
                .companyId(log.getCompanyId())
                .actorId(log.getActorId())
                .actorEmail(log.getActorEmail())
                .actorRole(log.getActorRole())
                .ipAddress(log.getIpAddress())
                .correlationId(log.getCorrelationId())
                .outcome(log.getOutcome())
                .reasonCode(log.getReasonCode())
                .changeSummary(log.getChangeSummary())
                .beforeState(log.getBeforeState())
                .afterState(log.getAfterState())
                .diffSummary(log.getDiffSummary())
                .previousHash(log.getPreviousHash())
                .recordHash(log.getRecordHash())
                .hashVerified(hashVerified)
                .timestamp(log.getTimestamp())
                .build();
    }
}
