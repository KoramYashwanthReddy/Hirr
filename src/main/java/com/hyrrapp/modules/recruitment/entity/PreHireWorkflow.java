package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "pre_hire_workflows",
        indexes = {
                @Index(name = "idx_phw_app_id", columnList = "application_id"),
                @Index(name = "idx_phw_candidate_id", columnList = "candidate_id"),
                @Index(name = "idx_phw_company_id", columnList = "company_id"),
                @Index(name = "idx_phw_offer_id", columnList = "offer_id"),
                @Index(name = "idx_phw_status", columnList = "status"),
                @Index(name = "idx_phw_readiness", columnList = "readiness_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireWorkflow {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "offer_version", nullable = false)
    private Integer offerVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private PreHireWorkflowStatus status = PreHireWorkflowStatus.INITIATED;

    @Enumerated(EnumType.STRING)
    @Column(name = "readiness_status", nullable = false, length = 50)
    @Builder.Default
    private FinalHiringReadinessStatus readinessStatus = FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION;

    @Column(name = "total_cases")
    @Builder.Default
    private Integer totalCases = 0;

    @Column(name = "verified_cases")
    @Builder.Default
    private Integer verifiedCases = 0;

    @Column(name = "waived_cases")
    @Builder.Default
    private Integer waivedCases = 0;

    @Column(name = "failed_cases")
    @Builder.Default
    private Integer failedCases = 0;

    @Column(name = "pending_cases")
    @Builder.Default
    private Integer pendingCases = 0;

    @Column(name = "target_start_date")
    private LocalDate targetStartDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "confirmed_by_user_id")
    private Long confirmedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "workflow", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PreHireVerificationCase> cases = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = PreHireWorkflowStatus.INITIATED;
        }
        if (this.readinessStatus == null) {
            this.readinessStatus = FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION;
        }
        if (this.totalCases == null) this.totalCases = 0;
        if (this.verifiedCases == null) this.verifiedCases = 0;
        if (this.waivedCases == null) this.waivedCases = 0;
        if (this.failedCases == null) this.failedCases = 0;
        if (this.pendingCases == null) this.pendingCases = 0;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

