package com.hyrrapp.common.continuity.entity;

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
@Table(name = "app_continuity_recovery_objectives")
public class ContinuityRecoveryObjectiveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "objective_id", nullable = false, unique = true, length = 64)
    private String objectiveId;

    @Column(name = "function_key", nullable = false, length = 64)
    private String functionKey;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "target_rto_seconds", nullable = false)
    private Integer targetRtoSeconds;

    @Column(name = "target_rpo_seconds", nullable = false)
    private Integer targetRpoSeconds;

    @Column(name = "approval_status", nullable = false, length = 32)
    @Builder.Default
    private String approvalStatus = "PROVISIONAL"; // PROVISIONAL, APPROVED, REJECTED

    @Column(name = "approver", length = 128)
    private String approver;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "last_tested_rto_seconds")
    private Integer lastTestedRtoSeconds;

    @Column(name = "last_tested_rpo_seconds")
    private Integer lastTestedRpoSeconds;

    @Column(name = "compliance_status", nullable = false, length = 32)
    @Builder.Default
    private String complianceStatus = "UNVERIFIED"; // COMPLIANT, NON_COMPLIANT, UNVERIFIED

    @Column(name = "justification", length = 500)
    private String justification;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
