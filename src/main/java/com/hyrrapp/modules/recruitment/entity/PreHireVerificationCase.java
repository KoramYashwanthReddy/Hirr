package com.hyrrapp.modules.recruitment.entity;

import com.hyrrapp.modules.recruitment.enums.PreHireRequirementCategory;
import com.hyrrapp.modules.recruitment.enums.VerificationCaseStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "pre_hire_verification_cases",
        indexes = {
                @Index(name = "idx_phvc_workflow_id", columnList = "workflow_id"),
                @Index(name = "idx_phvc_company_id", columnList = "company_id"),
                @Index(name = "idx_phvc_status", columnList = "status"),
                @Index(name = "idx_phvc_category", columnList = "category"),
                @Index(name = "idx_phvc_mandatory", columnList = "is_mandatory")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreHireVerificationCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id", nullable = false)
    private PreHireWorkflow workflow;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "template_id")
    private Long templateId;

    @Column(name = "requirement_key", nullable = false, length = 100)
    private String requirementKey;

    @Column(name = "requirement_name", nullable = false, length = 200)
    private String requirementName;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 60)
    private PreHireRequirementCategory category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private Boolean isMandatory = true;

    @Column(name = "evidence_required", nullable = false)
    @Builder.Default
    private Boolean evidenceRequired = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private VerificationCaseStatus status = VerificationCaseStatus.AWAITING_CANDIDATE_INFO;

    @Column(name = "reviewer_user_id")
    private Long reviewerUserId;

    @Column(name = "reviewer_name", length = 150)
    private String reviewerName;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "is_waived", nullable = false)
    @Builder.Default
    private Boolean isWaived = false;

    @Column(name = "waiver_reason", columnDefinition = "TEXT")
    private String waiverReason;

    @Column(name = "waived_by_user_id")
    private Long waivedByUserId;

    @Column(name = "waived_by_name", length = 150)
    private String waivedByName;

    @Column(name = "waived_at")
    private LocalDateTime waivedAt;

    @Column(name = "candidate_notes", columnDefinition = "TEXT")
    private String candidateNotes;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "verificationCase", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<PreHireEvidenceSubmission> submissions = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isMandatory == null) {
            this.isMandatory = true;
        }
        if (this.evidenceRequired == null) {
            this.evidenceRequired = true;
        }
        if (this.status == null) {
            this.status = Boolean.TRUE.equals(this.evidenceRequired)
                    ? VerificationCaseStatus.AWAITING_CANDIDATE_INFO
                    : VerificationCaseStatus.NOT_STARTED;
        }
        if (this.isWaived == null) {
            this.isWaived = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

