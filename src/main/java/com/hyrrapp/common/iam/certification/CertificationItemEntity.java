package com.hyrrapp.common.iam.certification;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.certification.CertificationModels.*;

@Entity
@Table(name = "iam_certification_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CertificationItemEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "campaign_id", nullable = false) private Long campaignId;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "reviewer_id", nullable = false) private Long reviewerId;
    @Column(name = "escalated_to_id") private Long escalatedToId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "item_type", nullable = false, length = 24) private CertItemType itemType;
    @Column(name = "source_record_id") private Long sourceRecordId;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Column(name = "is_inherited", nullable = false) @Builder.Default private boolean inherited = false;
    @Column(name = "inherited_from_role", length = 120) private String inheritedFromRole;
    @Column(name = "is_protected_permission", nullable = false) @Builder.Default private boolean protectedPermission = false;
    @Column(name = "is_privileged", nullable = false) @Builder.Default private boolean privileged = false;
    @Column(name = "snapshot_digest", nullable = false, length = 128) private String snapshotDigest;
    @Column(name = "snapshot_captured_at", nullable = false) private Instant snapshotCapturedAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private ReviewDecision decision = ReviewDecision.UNREVIEWED;
    @Column(name = "decision_justification", length = 500) private String decisionJustification;
    @Column(name = "decided_by") private Long decidedBy;
    @Column(name = "decided_at") private Instant decidedAt;
    @Enumerated(EnumType.STRING) @Column(name = "remediation_status", nullable = false, length = 24) @Builder.Default private RemediationStatus remediationStatus = RemediationStatus.NONE;
    @Column(name = "remediation_notes", length = 500) private String remediationNotes;
    @Column(name = "remediated_at") private Instant remediatedAt;
    @Column(name = "overdue_processed_at") private Instant overdueProcessedAt;
    @Column(name = "reminder_sent_at") private Instant reminderSentAt;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
