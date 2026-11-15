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
@Table(name = "app_security_incidents")
public class SecurityIncidentEntity {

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
    @Builder.Default
    private String severity = "SEV-3";

    @Column(name = "confidence_level", nullable = false, length = 32)
    @Builder.Default
    private String confidenceLevel = "MEDIUM";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "NEW";

    @Column(name = "detection_source", nullable = false, length = 64)
    private String detectionSource;

    @Column(name = "detection_fingerprint", length = 128)
    private String detectionFingerprint;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Integer occurrenceCount = 1;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "reported_by", nullable = false, length = 128)
    private String reportedBy;

    @Column(name = "assigned_owner", length = 128)
    private String assignedOwner;

    @Column(name = "incident_response_team", length = 128)
    private String incidentResponseTeam;

    @Column(name = "affected_services", length = 512)
    private String affectedServices;

    @Column(name = "affected_tenants", length = 512)
    private String affectedTenants;

    @Column(name = "affected_data_categories", length = 512)
    private String affectedDataCategories;

    @Column(name = "containment_status", nullable = false, length = 32)
    @Builder.Default
    private String containmentStatus = "NONE";

    @Column(name = "remediation_status", nullable = false, length = 32)
    @Builder.Default
    private String remediationStatus = "NOT_STARTED";

    @Column(name = "breach_status", nullable = false, length = 32)
    @Builder.Default
    private String breachStatus = "NOT_ASSESSED";

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "closure_reason", columnDefinition = "TEXT")
    private String closureReason;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closed_by", length = 128)
    private String closedBy;

    @Column(name = "post_incident_review_status", nullable = false, length = 32)
    @Builder.Default
    private String postIncidentReviewStatus = "NOT_REQUIRED";

    @Column(name = "first_observed_at", nullable = false)
    @Builder.Default
    private Instant firstObservedAt = Instant.now();

    @Column(name = "last_observed_at", nullable = false)
    @Builder.Default
    private Instant lastObservedAt = Instant.now();

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

