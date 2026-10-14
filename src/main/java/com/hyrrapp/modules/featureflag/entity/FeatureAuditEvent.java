package com.hyrrapp.modules.featureflag.entity;


import com.hyrrapp.modules.featureflag.dto.AuditOutcome;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "feature_audit_events",
        indexes = {
                @Index(name = "idx_fa_sequence", columnList = "sequence_number", unique = true),
                @Index(name = "idx_fa_timestamp", columnList = "timestamp"),
                @Index(name = "idx_fa_feature_key", columnList = "feature_key"),
                @Index(name = "idx_fa_resource", columnList = "resource_type, resource_id"),
                @Index(name = "idx_fa_event_type", columnList = "event_type"),
                @Index(name = "idx_fa_action", columnList = "action"),
                @Index(name = "idx_fa_actor_email", columnList = "actor_email"),
                @Index(name = "idx_fa_company_id", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, updatable = false, length = 36)
    private String eventId;

    @Column(name = "sequence_number", nullable = false, unique = true, updatable = false)
    private Long sequenceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 40)
    private FeatureAuditEventType eventType;

    @Column(name = "action", nullable = false, updatable = false, length = 60)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, updatable = false, length = 40)
    private FeatureAuditResourceType resourceType;

    @Column(name = "resource_id", updatable = false)
    private Long resourceId;

    @Column(name = "feature_key", updatable = false, length = 100)
    private String featureKey;

    @Column(name = "environment_key", updatable = false, length = 50)
    private String environmentKey;

    @Column(name = "company_id", updatable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, updatable = false, length = 20)
    private AuditOutcome outcome;

    @Column(name = "actor_id", updatable = false)
    private Long actorId;

    @Column(name = "actor_email", nullable = false, updatable = false, length = 120)
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, updatable = false, length = 30)
    private AuditActorType actorType;

    @Column(name = "ip_address", updatable = false, length = 64)
    private String ipAddress;

    @Column(name = "correlation_id", updatable = false, length = 64)
    private String correlationId;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private Instant timestamp;

    @Column(name = "before_state_json", updatable = false, columnDefinition = "TEXT")
    private String beforeStateJson;

    @Column(name = "after_state_json", updatable = false, columnDefinition = "TEXT")
    private String afterStateJson;

    @Column(name = "change_summary", updatable = false, length = 1500)
    private String changeSummary;

    @Column(name = "reason", updatable = false, length = 500)
    private String reason;

    @Column(name = "failure_category", updatable = false, length = 100)
    private String failureCategory;

    @Column(name = "previous_hash", updatable = false, length = 64)
    private String previousHash;

    @Column(name = "current_hash", nullable = false, updatable = false, length = 64)
    private String currentHash;

    @PrePersist
    protected void onCreate() {
        if (this.eventId == null) {
            this.eventId = UUID.randomUUID().toString();
        }
        if (this.timestamp == null) {
            this.timestamp = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        throw new UnsupportedOperationException("Audit records are immutable; update operations are strictly prohibited.");
    }

    @PreRemove
    protected void onRemove() {
        throw new UnsupportedOperationException("Audit records cannot be removed; deletion operations are strictly prohibited.");
    }
}
