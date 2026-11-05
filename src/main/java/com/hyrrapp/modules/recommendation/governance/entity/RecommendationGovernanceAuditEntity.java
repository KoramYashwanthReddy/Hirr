package com.hyrrapp.modules.recommendation.governance.entity;

import com.hyrrapp.modules.recommendation.governance.enums.GovernanceAuditAction;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit trail entity for recommendation governance operations (Module 32).
 */
@Entity
@Table(
        name = "recommendation_governance_audits",
        indexes = {
                @Index(name = "idx_rec_gov_audit_action_time", columnList = "action, timestamp"),
                @Index(name = "idx_rec_gov_audit_entity", columnList = "entity_type, entity_id"),
                @Index(name = "idx_rec_gov_audit_tenant", columnList = "tenant_id, timestamp")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationGovernanceAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 50)
    private GovernanceAuditAction action;

    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType;

    @Column(name = "entity_id", nullable = false, length = 100)
    private String entityId;

    @Column(name = "performed_by", nullable = false, length = 100)
    private String performedBy;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "details", length = 2000)
    private String details;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }
}

