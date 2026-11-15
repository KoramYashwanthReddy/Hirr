package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_incidents", indexes = {
    @Index(name = "idx_sec_inc_ref", columnList = "incident_reference"),
    @Index(name = "idx_sec_inc_cat", columnList = "category"),
    @Index(name = "idx_sec_inc_sev", columnList = "severity"),
    @Index(name = "idx_sec_inc_status", columnList = "status"),
    @Index(name = "idx_sec_inc_company", columnList = "company_id"),
    @Index(name = "idx_sec_inc_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportSecurityIncidentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_reference", nullable = false, unique = true, length = 64)
    private String incidentReference;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "severity", nullable = false, length = 32)
    private String severity; // CRITICAL, HIGH, MEDIUM, LOW

    @Column(name = "priority", nullable = false, length = 32)
    private String priority; // CRITICAL, HIGH, MEDIUM, LOW

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "NEW";

    @Column(name = "detection_source", nullable = false, length = 64)
    private String detectionSource;

    @Column(name = "detection_timestamp", nullable = false)
    @Builder.Default
    private OffsetDateTime detectionTimestamp = OffsetDateTime.now();

    @Column(name = "reported_by", nullable = false, length = 128)
    private String reportedBy;

    @Column(name = "assigned_investigator", length = 128)
    private String assignedInvestigator;

    @Column(name = "incident_owner", length = 128)
    private String incidentOwner;

    @Column(name = "affected_systems", length = 512)
    private String affectedSystems;

    @Column(name = "affected_resources", length = 512)
    private String affectedResources;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "impact_assessment", columnDefinition = "TEXT")
    private String impactAssessment;

    @Column(name = "root_cause_summary", columnDefinition = "TEXT")
    private String rootCauseSummary;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "false_positive_reason", columnDefinition = "TEXT")
    private String falsePositiveReason;

    @Column(name = "related_audit_event_id", length = 64)
    private String relatedAuditEventId;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "closed_by", length = 128)
    private String closedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

