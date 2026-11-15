package com.hyrrapp.modules.application.transparency.entity;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "application_response_commitments",
        indexes = {
                @Index(name = "idx_app_resp_commit_app_id", columnList = "application_id"),
                @Index(name = "idx_app_resp_commit_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_app_resp_commit_expected_date", columnList = "expected_response_date"),
                @Index(name = "idx_app_resp_commit_app_created", columnList = "application_id, created_at"),
                @Index(name = "idx_arc_app_status", columnList = "application_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationResponseCommitment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private JobApplication application;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "commitment_type", nullable = false, length = 50)
    private CommitmentType commitmentType;

    @Column(name = "expected_response_date", nullable = false)
    private LocalDateTime expectedResponseDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CommitmentStatus status = CommitmentStatus.UPCOMING;

    @Column(name = "candidate_explanation", nullable = false, columnDefinition = "TEXT")
    private String candidateExplanation;

    @Column(name = "revision_reason", columnDefinition = "TEXT")
    private String revisionReason;

    @Column(name = "previous_expected_date")
    private LocalDateTime previousExpectedDate;

    @Column(name = "revision_count", nullable = false)
    @Builder.Default
    private Integer revisionCount = 0;

    @Column(name = "met_at")
    private LocalDateTime metAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = CommitmentStatus.UPCOMING;
        }
        if (this.revisionCount == null) {
            this.revisionCount = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isOverdueNow() {
        return this.status == CommitmentStatus.UPCOMING &&
                this.expectedResponseDate != null &&
                LocalDateTime.now().isAfter(this.expectedResponseDate);
    }

    public CommitmentStatus getComputedStatus() {
        if (this.status == CommitmentStatus.UPCOMING && isOverdueNow()) {
            return CommitmentStatus.OVERDUE;
        }
        return this.status;
    }
}

