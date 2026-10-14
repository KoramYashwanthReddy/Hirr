package com.hyrrapp.modules.integration.governance.entity;

import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_governance_audit_logs",
        indexes = {
                @Index(name = "idx_gov_aud_seq_scope", columnList = "sequence_number, scope, company_id"),
                @Index(name = "idx_gov_aud_created", columnList = "created_at"),
                @Index(name = "idx_gov_aud_company_created", columnList = "company_id, created_at"),
                @Index(name = "idx_gov_aud_event_type", columnList = "event_type"),
                @Index(name = "idx_gov_aud_hash", columnList = "record_hash"),
                @Index(name = "idx_gov_aud_legal_hold", columnList = "legal_hold")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationGovernanceAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sequence_number", nullable = false)
    private Long sequenceNumber;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(name = "record_hash", nullable = false, length = 64)
    private String recordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 60)
    private GovernanceEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private GovernanceEventSeverity severity;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    @Builder.Default
    private IntegrationScope scope = IntegrationScope.PLATFORM;

    @Column(name = "resource_type", nullable = false, length = 60)
    private String resourceType;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "client_ip", length = 50)
    private String clientIp;

    @Column(name = "action_summary", nullable = false, length = 1000)
    private String actionSummary;

    @Column(name = "details_json", columnDefinition = "TEXT")
    private String detailsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    @Builder.Default
    private GovernanceOutcome outcome = GovernanceOutcome.SUCCESS;

    @Column(name = "justification", length = 1000)
    private String justification;

    @Column(name = "is_immutable", nullable = false)
    @Builder.Default
    private Boolean isImmutable = true;

    @Column(name = "legal_hold", nullable = false)
    @Builder.Default
    private Boolean legalHold = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.isImmutable == null) {
            this.isImmutable = true;
        }
        if (this.legalHold == null) {
            this.legalHold = false;
        }
        if (this.outcome == null) {
            this.outcome = GovernanceOutcome.SUCCESS;
        }
        if (this.scope == null) {
            this.scope = IntegrationScope.PLATFORM;
        }
    }
}
