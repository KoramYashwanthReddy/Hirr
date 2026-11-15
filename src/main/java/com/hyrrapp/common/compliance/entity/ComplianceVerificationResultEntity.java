package com.hyrrapp.common.compliance.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_compliance_verification_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceVerificationResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "result_id", length = 60, nullable = false, unique = true)
    private String resultId;

    @Column(name = "assessment_id", length = 60, nullable = false)
    private String assessmentId;

    @Column(name = "control_id", length = 60, nullable = false)
    private String controlId;

    @Column(name = "outcome", length = 40, nullable = false)
    private String outcome; // PASS, FAIL, INCONCLUSIVE, NOT_RUN, NOT_APPLICABLE

    @Column(name = "execution_notes", columnDefinition = "TEXT")
    private String executionNotes;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Integer durationMs = 0;

    @Column(name = "evidence_id", length = 60)
    private String evidenceId;

    @Column(name = "verified_at", nullable = false)
    @Builder.Default
    private Instant verifiedAt = Instant.now();
}

