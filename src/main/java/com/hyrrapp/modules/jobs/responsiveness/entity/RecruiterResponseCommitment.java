package com.hyrrapp.modules.jobs.responsiveness.entity;

import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruiter_response_commitments",
        indexes = {
                @Index(name = "idx_rrc_company_status", columnList = "company_id, status"),
                @Index(name = "idx_rrc_job_status", columnList = "job_id, status"),
                @Index(name = "idx_rrc_scope", columnList = "commitment_scope"),
                @Index(name = "idx_rrc_effective", columnList = "effective_from, effective_to"),
                @Index(name = "idx_rrc_company_job", columnList = "company_id, job_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruiterResponseCommitment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "commitment_scope", nullable = false, length = 20)
    private CommitmentScope scope;

    @Column(name = "expected_duration_value", nullable = false)
    private Integer expectedDurationValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "expected_duration_unit", nullable = false, length = 20)
    private CommitmentDurationUnit expectedDurationUnit;

    @Column(name = "candidate_explanation", nullable = false, columnDefinition = "TEXT")
    private String candidateExplanation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private CommitmentLifecycleStatus status = CommitmentLifecycleStatus.ACTIVE;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (effectiveFrom == null) {
            effectiveFrom = LocalDateTime.now();
        }
        if (status == null) {
            status = CommitmentLifecycleStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean isCurrentlyEffective(LocalDateTime now) {
        if (status != CommitmentLifecycleStatus.ACTIVE) {
            return false;
        }
        LocalDateTime checkTime = now != null ? now : LocalDateTime.now();
        if (effectiveFrom != null && checkTime.isBefore(effectiveFrom)) {
            return false;
        }
        if (effectiveTo != null && checkTime.isAfter(effectiveTo)) {
            return false;
        }
        return true;
    }

    public String formatDuration() {
        if (expectedDurationUnit == null || expectedDurationValue == null) {
            return "N/A";
        }
        return expectedDurationUnit.format(expectedDurationValue);
    }
}

