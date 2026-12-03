package com.hyrrapp.common.iam.remediation;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_remediation_history")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediationHistoryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "remediation_case_id") private Long remediationCaseId;
    @Column(name = "exception_id") private Long exceptionId;
    @Column(name = "risk_acceptance_id") private Long riskAcceptanceId;
    @Column(name = "principal_id") private Long principalId;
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
