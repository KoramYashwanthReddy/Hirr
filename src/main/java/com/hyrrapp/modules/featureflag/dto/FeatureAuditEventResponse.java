package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAuditEventResponse {

    private Long id;
    private String eventId;
    private Long sequenceNumber;
    private FeatureAuditEventType eventType;
    private String action;
    private FeatureAuditResourceType resourceType;
    private Long resourceId;
    private String featureKey;
    private String environmentKey;
    private Long companyId;
    private AuditOutcome outcome;
    private Long actorId;
    private String actorEmail;
    private AuditActorType actorType;
    private String ipAddress;
    private String correlationId;
    private Instant timestamp;
    private String beforeStateJson;
    private String afterStateJson;
    private String changeSummary;
    private String reason;
    private String failureCategory;
    private String previousHash;
    private String currentHash;

    public static FeatureAuditEventResponse fromEntity(FeatureAuditEvent event) {
        if (event == null) return null;
        return FeatureAuditEventResponse.builder()
                .id(event.getId())
                .eventId(event.getEventId())
                .sequenceNumber(event.getSequenceNumber())
                .eventType(event.getEventType())
                .action(event.getAction())
                .resourceType(event.getResourceType())
                .resourceId(event.getResourceId())
                .featureKey(event.getFeatureKey())
                .environmentKey(event.getEnvironmentKey())
                .companyId(event.getCompanyId())
                .outcome(event.getOutcome())
                .actorId(event.getActorId())
                .actorEmail(event.getActorEmail())
                .actorType(event.getActorType())
                .ipAddress(event.getIpAddress())
                .correlationId(event.getCorrelationId())
                .timestamp(event.getTimestamp())
                .beforeStateJson(event.getBeforeStateJson())
                .afterStateJson(event.getAfterStateJson())
                .changeSummary(event.getChangeSummary())
                .reason(event.getReason())
                .failureCategory(event.getFailureCategory())
                .previousHash(event.getPreviousHash())
                .currentHash(event.getCurrentHash())
                .build();
    }
}
