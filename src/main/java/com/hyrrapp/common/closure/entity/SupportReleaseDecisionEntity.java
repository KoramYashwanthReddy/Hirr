package com.hyrrapp.common.closure.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_release_decisions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportReleaseDecisionEntity {

    @Id
    @Column(name = "decision_id", length = 64)
    private String decisionId;

    @Column(name = "release_version", length = 64, nullable = false)
    private String releaseVersion;

    @Column(name = "outcome", length = 64, nullable = false)
    private String outcome; // APPROVED_FOR_PRODUCTION_RELEASE, CONDITIONALLY_ACCEPTABLE, NOT_APPROVED, INSUFFICIENT_EVIDENCE

    @Column(name = "rationale", columnDefinition = "TEXT", nullable = false)
    private String rationale;

    @Column(name = "release_digest_sha256", length = 128, nullable = false)
    private String releaseDigestSha256;

    @Column(name = "mandatory_gates_passed", nullable = false)
    private Boolean mandatoryGatesPassed;

    @Column(name = "authorized_by", length = 64, nullable = false)
    private String authorizedBy;

    @Column(name = "authorized_role", length = 64, nullable = false)
    private String authorizedRole;

    @Column(name = "authorized_at")
    private Instant authorizedAt;

    @Column(name = "status", length = 32, nullable = false)
    private String status;

    @PrePersist
    public void onPrePersist() {
        if (authorizedAt == null) {
            authorizedAt = Instant.now();
        }
        if (status == null) {
            status = "RATIFIED";
        }
        if (mandatoryGatesPassed == null) {
            mandatoryGatesPassed = true;
        }
    }
}

