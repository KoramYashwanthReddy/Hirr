package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_compliance_audit_history")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceAuditHistoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "policy_id") private Long policyId;
    @Column(name = "control_id") private Long controlId;
    @Column(name = "evidence_id") private Long evidenceId;
    @Column(name = "assessment_id") private Long assessmentId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "event_type", nullable = false, length = 48) private String eventType;
    @Column(name = "previous_status", length = 32) private String previousStatus;
    @Column(name = "new_status", nullable = false, length = 32) private String newStatus;
    @Column(name = "actor_id") private Long actorId;
    @Column(name = "actor_username", nullable = false, length = 160) private String actorUsername;
    @Column(nullable = false, length = 500) private String details;
    @Column(name = "correlation_id", length = 120) private String correlationId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
