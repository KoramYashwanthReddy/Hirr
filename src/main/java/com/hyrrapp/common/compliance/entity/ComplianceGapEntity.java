package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_compliance_gaps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceGapEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "gap_id", length = 60, nullable = false, unique = true)
    private String gapId;

    @Column(name = "control_id", length = 60, nullable = false)
    private String controlId;

    @Column(name = "requirement_id", length = 60)
    private String requirementId;

    @Column(name = "title", length = 200, nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "severity", length = 40, nullable = false)
    @Builder.Default
    private String severity = "HIGH"; // CRITICAL, HIGH, MEDIUM, LOW

    @Column(name = "status", length = 40, nullable = false)
    @Builder.Default
    private String status = "OPEN"; // OPEN, TRIAGED, ASSIGNED, REMEDIATION_IN_PROGRESS, PENDING_VERIFICATION, RESOLVED, ACCEPTED_EXCEPTION, REOPENED

    @Column(name = "assigned_owner", length = 100)
    private String assignedOwner;

    @Column(name = "target_remediation_date")
    private Instant targetRemediationDate;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

