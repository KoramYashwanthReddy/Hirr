package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditPlatformEventEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditEventDto {
    private String eventId;
    private String eventType;
    private String eventCategory;
    private String schemaVersion;
    private String actorType;
    private String actorId;
    private String actorEmail;
    private String actorRole;
    private Long companyId;
    private String companyScope;
    private String targetResourceType;
    private String targetResourceId;
    private String action;
    private String outcome;
    private String reason;
    private String correlationId;
    private String sourceComponent;
    private String metadataJson;
    private String retentionCategory;
    private String chainPartitionKey;
    private Long chainSequence;
    private String previousRecordHash;
    private String integrityHash;
    private Instant eventTimestamp;
    private Instant recordedAt;

    public static AuditEventDto fromEntity(AuditPlatformEventEntity entity) {
        if (entity == null) return null;
        return AuditEventDto.builder()
                .eventId(entity.getEventId())
                .eventType(entity.getEventType())
                .eventCategory(entity.getEventCategory())
                .schemaVersion(entity.getSchemaVersion())
                .actorType(entity.getActorType())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .actorRole(entity.getActorRole())
                .companyId(entity.getCompanyId())
                .companyScope(entity.getCompanyScope())
                .targetResourceType(entity.getTargetResourceType())
                .targetResourceId(entity.getTargetResourceId())
                .action(entity.getAction())
                .outcome(entity.getOutcome())
                .reason(entity.getReason())
                .correlationId(entity.getCorrelationId())
                .sourceComponent(entity.getSourceComponent())
                .metadataJson(entity.getMetadataJson())
                .retentionCategory(entity.getRetentionCategory())
                .chainPartitionKey(entity.getChainPartitionKey())
                .chainSequence(entity.getChainSequence())
                .previousRecordHash(entity.getPreviousRecordHash())
                .integrityHash(entity.getIntegrityHash())
                .eventTimestamp(entity.getEventTimestamp())
                .recordedAt(entity.getRecordedAt())
                .build();
    }
}

