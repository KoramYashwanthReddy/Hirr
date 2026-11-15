package com.hyrrapp.common.accessibility.entity;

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
@Table(name = "app_accessibility_remediations")
public class AccessibilityRemediationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "remediation_id", nullable = false, unique = true, length = 64)
    private String remediationId;

    @Column(name = "issue_id", nullable = false, length = 64)
    private String issueId;

    @Column(name = "remediation_summary", nullable = false, length = 500)
    private String remediationSummary;

    @Column(name = "changes_applied_json", columnDefinition = "TEXT")
    private String changesAppliedJson;

    @Column(name = "verification_method", nullable = false, length = 64)
    @Builder.Default
    private String verificationMethod = "AUTOMATED_RETEST"; // AUTOMATED_RETEST, SCREEN_READER_NVDA, KEYBOARD_TRAVERSAL, HIGH_CONTRAST_VALIDATION

    @Column(name = "remediated_by", nullable = false, length = 128)
    private String remediatedBy;

    @Column(name = "verified_by", length = 128)
    private String verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "remediation_status", nullable = false, length = 32)
    @Builder.Default
    private String remediationStatus = "APPLIED"; // APPLIED, VERIFIED, REJECTED

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

