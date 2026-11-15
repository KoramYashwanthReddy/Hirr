package com.hyrrapp.modules.support.audit.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_audit_findings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuditFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false, unique = true, length = 64)
    private String findingId;

    @Column(name = "audit_run_id", nullable = false, length = 64)
    private String auditRunId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private FindingCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    private FindingSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 32)
    private FindingVerificationStatus verificationStatus;

    @Column(name = "summary", nullable = false, length = 500)
    private String summary;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "evidence_references", nullable = false, columnDefinition = "TEXT")
    private String evidenceReferences;

    @Column(name = "affected_component", nullable = false, length = 200)
    private String affectedComponent;

    @Column(name = "recommended_action", nullable = false, columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "resolution_status", nullable = false, length = 32)
    @Builder.Default
    private String resolutionStatus = "OPEN";

    @Column(name = "detection_timestamp", nullable = false)
    @Builder.Default
    private LocalDateTime detectionTimestamp = LocalDateTime.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

