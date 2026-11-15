package com.hyrrapp.modules.support.audit.platform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_audit_suspicious_alerts", indexes = {
        @Index(name = "idx_sasa_alert_id", columnList = "alertId"),
        @Index(name = "idx_sasa_status", columnList = "status"),
        @Index(name = "idx_sasa_severity", columnList = "severity"),
        @Index(name = "idx_sasa_company_scope", columnList = "companyScope"),
        @Index(name = "idx_sasa_actor", columnList = "actorEmail, createdAt DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAuditSuspiciousAlertEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "alert_id", nullable = false, unique = true, length = 64)
    private String alertId;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "rule_name", nullable = false, length = 128)
    private String ruleName;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, ACKNOWLEDGED, INVESTIGATING, RESOLVED, FALSE_POSITIVE

    @Column(name = "actor_email", nullable = false, length = 255)
    private String actorEmail;

    @Column(name = "company_scope", nullable = false, length = 128)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "triggering_event_ids", columnDefinition = "TEXT")
    private String triggeringEventIds; // comma-separated or JSON list of eventIds

    @Column(name = "detection_details", columnDefinition = "TEXT")
    private String detectionDetails;

    @Column(name = "assigned_investigator", length = 255)
    private String assignedInvestigator;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Column(name = "resolved_at")
    private Instant resolvedAt;
}

