package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_regression_evidence_records",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srer_ref", columnNames = {"evidence_reference"})
        },
        indexes = {
                @Index(name = "idx_srer_ref", columnList = "evidence_reference"),
                @Index(name = "idx_srer_resolution_id", columnList = "resolution_id"),
                @Index(name = "idx_srer_criterion_id", columnList = "criterion_id"),
                @Index(name = "idx_srer_review_status", columnList = "review_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRegressionEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "evidence_reference", nullable = false, unique = true, length = 64)
    private String evidenceReference;

    @Column(name = "resolution_id", nullable = false)
    private Long resolutionId;

    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "criterion_id")
    private Long criterionId;

    @Column(name = "evidence_id", length = 64)
    private String evidenceId;

    @Column(name = "evidence_category", nullable = false, length = 64)
    @Builder.Default
    private String evidenceCategory = "FUNCTIONAL_TEST_LOG";

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "evidence_source", nullable = false, length = 64)
    @Builder.Default
    private String evidenceSource = "AUTOMATED_CI";

    @Column(name = "test_or_build_reference", length = 128)
    private String testOrBuildReference;

    @Column(name = "app_version", length = 64)
    private String appVersion;

    @Column(name = "environment", length = 64)
    @Builder.Default
    private String environment = "STAGING";

    @Column(name = "test_outcome", nullable = false, length = 64)
    @Builder.Default
    private String testOutcome = "PASSED";

    @Column(name = "payload_or_url", columnDefinition = "TEXT")
    private String payloadOrUrl;

    @Column(name = "review_status", nullable = false, length = 64)
    @Builder.Default
    private String reviewStatus = "PENDING_REVIEW";

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "reviewed_by_id", length = 64)
    private String reviewedById;

    @Column(name = "reviewed_by_name", length = 128)
    private String reviewedByName;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "submitted_by_id", nullable = false, length = 64)
    private String submittedById;

    @Column(name = "submitted_by_name", nullable = false, length = 128)
    private String submittedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

