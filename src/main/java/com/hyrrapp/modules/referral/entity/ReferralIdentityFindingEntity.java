package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.EvidenceVerificationStatus;
import com.hyrrapp.modules.referral.model.IdentityDetectionMethod;
import com.hyrrapp.modules.referral.model.IdentityFindingStatus;
import com.hyrrapp.modules.referral.model.IdentityMatchConfidence;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity representing an atomic, explainable identity relationship finding.
 */
@Entity
@Table(
        name = "referral_identity_findings",
        indexes = {
                @Index(name = "idx_ref_ident_find_eval", columnList = "evaluation_id"),
                @Index(name = "idx_ref_ident_find_referral", columnList = "referral_id"),
                @Index(name = "idx_ref_ident_find_company", columnList = "company_id"),
                @Index(name = "idx_ref_ident_find_reason", columnList = "reason_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralIdentityFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private ReferralIdentityEvaluationEntity evaluation;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, length = 64)
    private IdentityRelationshipType relationshipType;

    @Enumerated(EnumType.STRING)
    @Column(name = "detection_method", nullable = false, length = 64)
    private IdentityDetectionMethod detectionMethod;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "evidence_source", nullable = false, length = 64)
    private String evidenceSource;

    @Column(name = "evidence_reference", nullable = false, length = 255)
    private String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private EvidenceVerificationStatus verificationStatus = EvidenceVerificationStatus.UNVERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_confidence", nullable = false, length = 32)
    @Builder.Default
    private IdentityMatchConfidence matchConfidence = IdentityMatchConfidence.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "finding_status", nullable = false, length = 32)
    @Builder.Default
    private IdentityFindingStatus findingStatus = IdentityFindingStatus.ACTIVE;

    @Column(name = "evidence_metadata", columnDefinition = "TEXT")
    private String evidenceMetadata;

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime detectedAt = LocalDateTime.now();
}

