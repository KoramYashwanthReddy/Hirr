package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_access_review_items", indexes = {
    @Index(name = "idx_sec_ari_id", columnList = "item_id"),
    @Index(name = "idx_sec_ari_camp", columnList = "campaign_id"),
    @Index(name = "idx_sec_ari_sub", columnList = "subject_identifier"),
    @Index(name = "idx_sec_ari_rev", columnList = "assigned_reviewer"),
    @Index(name = "idx_sec_ari_dec", columnList = "decision")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAccessReviewItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "item_id", nullable = false, unique = true, length = 64)
    private String itemId;

    @Column(name = "campaign_id", nullable = false, length = 64)
    private String campaignId;

    @Column(name = "subject_type", nullable = false, length = 64)
    private String subjectType; // USER, SERVICE_IDENTITY

    @Column(name = "subject_identifier", nullable = false, length = 128)
    private String subjectIdentifier;

    @Column(name = "subject_display_name", nullable = false, length = 128)
    private String subjectDisplayName;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "assigned_role", nullable = false, length = 64)
    private String assignedRole;

    @Column(name = "effective_permissions", length = 512)
    private String effectivePermissions;

    @Column(name = "assigned_reviewer", nullable = false, length = 128)
    private String assignedReviewer;

    @Column(name = "decision", nullable = false, length = 32)
    @Builder.Default
    private String decision = "PENDING"; // PENDING, APPROVE, REVOKE, MODIFY, ESCALATE, INSUFFICIENT_INFORMATION

    @Column(name = "decision_rationale", columnDefinition = "TEXT")
    private String decisionRationale;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decided_by", length = 128)
    private String decidedBy;

    @Column(name = "remediation_status", nullable = false, length = 32)
    @Builder.Default
    private String remediationStatus = "NOT_REQUIRED"; // NOT_REQUIRED, PENDING, EXECUTED, MANUAL_PENDING, FAILED

    @Column(name = "remediation_notes", columnDefinition = "TEXT")
    private String remediationNotes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

