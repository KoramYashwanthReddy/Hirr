package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.ReferralDefectCategory;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity representing an isolated, reviewable referral data integrity quarantine record (Module 09).
 */
@Entity
@Table(name = "referral_quarantine_records")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralQuarantineRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quarantine_uuid", nullable = false, unique = true, length = 64)
    private String quarantineUuid;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType;

    @Column(name = "record_id")
    private Long recordId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "defect_category", nullable = false, length = 64)
    private ReferralDefectCategory defectCategory;

    @Column(name = "defect_description", nullable = false, length = 500)
    private String defectDescription;

    @Column(name = "payload_snapshot", columnDefinition = "TEXT")
    private String payloadSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "remediation_status", nullable = false, length = 32)
    @Builder.Default
    private ReferralRemediationStatus remediationStatus = ReferralRemediationStatus.UNRESOLVED;

    @Column(name = "remediation_action", length = 64)
    private String remediationAction;

    @Column(name = "remediation_notes", columnDefinition = "TEXT")
    private String remediationNotes;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "quarantined_at", nullable = false, updatable = false)
    private LocalDateTime quarantinedAt;

    @PrePersist
    protected void onCreate() {
        if (this.quarantinedAt == null) {
            this.quarantinedAt = LocalDateTime.now();
        }
    }
}

