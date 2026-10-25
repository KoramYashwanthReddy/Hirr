package com.hyrrapp.applications.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;

@Entity
@Table(
        name = "job_applications",
        indexes = {
                @Index(name = "idx_apps_user_id", columnList = "user_id"),
                @Index(name = "idx_apps_job_id", columnList = "job_id"),
                @Index(name = "idx_apps_company_id", columnList = "company_id"),
                @Index(name = "idx_apps_company_status", columnList = "company_id, status"),
                @Index(name = "idx_apps_job_status", columnList = "job_id, status"),
                @Index(name = "idx_apps_user_status", columnList = "user_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "candidate_email", length = 150)
    private String candidateEmail;

    @Column(name = "candidate_name", length = 150)
    private String candidateName;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "company_name", length = 100)
    private String companyName;

    @Column(name = "job_title", length = 150)
    private String jobTitle;

    @Column(name = "job_url", length = 500)
    private String jobUrl;

    @Column(name = "location", length = 100)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", length = 30)
    private EmploymentType employmentType;

    @Column(name = "salary", precision = 15, scale = 2)
    private BigDecimal salary;

    @Column(name = "applied_date")
    private LocalDate appliedDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    @Column(name = "notes", length = 4000)
    private String notes;

    @Column(name = "resume_document_id")
    private Long resumeDocumentId;

    @Column(name = "form_version_id")
    private Long formVersionId;

    @Column(name = "form_answers_json", columnDefinition = "TEXT")
    private String formAnswersJson;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;

    @Column(name = "assigned_recruiter_id")
    private Long assignedRecruiterId;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.appliedDate == null) {
            this.appliedDate = LocalDate.now();
        }
        if (this.status == null) {
            this.status = ApplicationStatus.APPLIED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
