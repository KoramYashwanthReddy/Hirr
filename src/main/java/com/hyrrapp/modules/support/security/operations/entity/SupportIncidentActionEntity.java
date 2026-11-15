package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_incident_actions", indexes = {
    @Index(name = "idx_sec_inc_act_ref", columnList = "incident_reference")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportIncidentActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_reference", nullable = false, unique = true, length = 64)
    private String actionReference;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType; // REVOKE_CREDENTIAL, DISABLE_INTEGRATION, RESTRICT_ACCOUNT, INVALIDATE_SESSIONS, ROTATE_ENCRYPTION_KEY, MANUAL_REMEDIATION

    @Column(name = "target_resource", nullable = false, length = 256)
    private String targetResource;

    @Column(name = "requested_by", nullable = false, length = 128)
    private String requestedBy;

    @Column(name = "execution_status", nullable = false, length = 32)
    @Builder.Default
    private String executionStatus = "PENDING"; // PENDING, EXECUTED, FAILED, CANCELLED

    @Column(name = "execution_result", columnDefinition = "TEXT")
    private String executionResult;

    @Column(name = "executed_at")
    private OffsetDateTime executedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}

