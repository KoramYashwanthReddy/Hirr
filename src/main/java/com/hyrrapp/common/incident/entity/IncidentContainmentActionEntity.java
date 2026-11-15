package com.hyrrapp.common.incident.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_incident_containment_actions")
public class IncidentContainmentActionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "action_id", nullable = false, unique = true, length = 64)
    private String actionId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "action_type", nullable = false, length = 64)
    private String actionType;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType;

    @Column(name = "target_identifier", nullable = false, length = 256)
    private String targetIdentifier;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "expected_impact", columnDefinition = "TEXT")
    private String expectedImpact;

    @Column(name = "execution_outcome", columnDefinition = "TEXT")
    private String executionOutcome;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "reversed", nullable = false)
    @Builder.Default
    private Boolean reversed = false;

    @Column(name = "reversed_at")
    private Instant reversedAt;

    @Column(name = "reversed_by", length = 128)
    private String reversedBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

