package com.hyrrapp.modules.support.trustsafety.evidence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_evidence_integrity_logs", indexes = {
        @Index(name = "idx_tseil_evidence_id", columnList = "evidence_id"),
        @Index(name = "idx_tseil_evidence_ref", columnList = "evidence_reference"),
        @Index(name = "idx_tseil_status", columnList = "verification_status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyEvidenceIntegrityLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evidence_id", nullable = false)
    private Long evidenceId;

    @Column(name = "evidence_reference", nullable = false, length = 64)
    private String evidenceReference;

    @Column(name = "expected_digest", nullable = false, length = 64)
    private String expectedDigest;

    @Column(name = "computed_digest", nullable = false, length = 64)
    private String computedDigest;

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "VERIFIED";

    @Column(name = "verified_by_id", nullable = false, length = 64)
    private String verifiedById;

    @Column(name = "verified_by_name", nullable = false, length = 255)
    private String verifiedByName;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "verified_at", nullable = false)
    private LocalDateTime verifiedAt;

    @PrePersist
    protected void onCreate() {
        if (verifiedAt == null) {
            verifiedAt = LocalDateTime.now();
        }
    }
}

