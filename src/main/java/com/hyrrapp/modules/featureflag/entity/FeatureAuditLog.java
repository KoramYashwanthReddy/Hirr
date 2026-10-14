package com.hyrrapp.modules.featureflag.entity;

import com.hyrrapp.modules.featureflag.dto.AuditCategory;
import com.hyrrapp.modules.featureflag.dto.AuditOutcome;
import com.hyrrapp.modules.featureflag.dto.AuditResourceType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "feature_audit_logs",
        indexes = {
                @Index(name = "idx_fal_timestamp", columnList = "timestamp"),
                @Index(name = "idx_fal_action", columnList = "action"),
                @Index(name = "idx_fal_feature_key", columnList = "feature_key"),
                @Index(name = "idx_fal_resource", columnList = "resource_type, resource_id"),
                @Index(name = "idx_fal_category", columnList = "category"),
                @Index(name = "idx_fal_actor", columnList = "actor_email"),
                @Index(name = "idx_fal_correlation", columnList = "correlation_id"),
                @Index(name = "idx_fal_company", columnList = "company_id"),
                @Index(name = "idx_fal_outcome", columnList = "outcome")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private AuditCategory category;

    @Column(name = "action", nullable = false, length = 60)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, length = 30)
    private AuditResourceType resourceType;

    @Column(name = "resource_id", length = 64)
    private String resourceId;

    @Column(name = "feature_key", length = 100)
    private String featureKey;

    @Column(name = "environment_key", length = 50)
    private String environmentKey;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_email", length = 120)
    private String actorEmail;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "ip_address", length = 50)
    private String ipAddress;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    private AuditOutcome outcome;

    @Column(name = "reason_code", length = 50)
    private String reasonCode;

    @Column(name = "change_summary", length = 1000)
    private String changeSummary;

    @Column(name = "before_state", columnDefinition = "TEXT")
    private String beforeState;

    @Column(name = "after_state", columnDefinition = "TEXT")
    private String afterState;

    @Column(name = "diff_summary", columnDefinition = "TEXT")
    private String diffSummary;

    @Column(name = "previous_hash", length = 64)
    private String previousHash;

    @Column(name = "record_hash", nullable = false, length = 64)
    private String recordHash;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private Instant timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = Instant.now();
        }
        if (this.eventId == null || this.eventId.isBlank()) {
            this.eventId = UUID.randomUUID().toString();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        throw new IllegalStateException("Feature audit records are immutable and append-only. Modification is forbidden.");
    }

    @PreRemove
    protected void onRemove() {
        throw new IllegalStateException("Feature audit records are immutable and append-only. Deletion is forbidden.");
    }
}
