package com.hyrrapp.modules.application.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "job_applications",
        indexes = {
                @Index(name = "idx_job_applications_user_id", columnList = "user_id"),
                @Index(name = "idx_job_applications_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_job_applications_user_status", columnList = "user_id, status"),
                @Index(name = "idx_job_applications_created_at", columnList = "created_at"),
                @Index(name = "idx_job_applications_company", columnList = "company_name"),
                @Index(name = "idx_job_applications_resume_doc", columnList = "resume_document_id"),
                @Index(name = "idx_job_applications_job_id", columnList = "job_id"),
                @Index(name = "idx_job_applications_company_id", columnList = "company_id"),
                @Index(name = "idx_job_applications_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_job_applications_job_status", columnList = "job_id, status")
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

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "user_id", nullable = true)
    private User user;

    @Column(name = "user_id", insertable = false, updatable = false)
    private Long userId;

    public Long getUserId() {
        if (this.userId != null) {
            return this.userId;
        }
        return this.user != null ? this.user.getId() : null;
    }

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name", nullable = true, length = 100)
    private String companyName;

    @Column(name = "job_title", nullable = true, length = 100)
    private String jobTitle;

    @Column(name = "job_url", length = 500)
    private String jobUrl;

    @Column(name = "location", length = 100)
    private String location;

    @Convert(converter = EmploymentTypeConverter.class)
    @Column(name = "employment_type", length = 30)
    private EmploymentType employmentType;

    @Column(name = "salary", precision = 15, scale = 2)
    private BigDecimal salary;

    @Column(name = "applied_date", nullable = true)
    private LocalDate appliedDate;

    @Convert(converter = ApplicationStatusConverter.class)
    @Column(name = "status", nullable = true, length = 30)
    @Builder.Default
    private ApplicationStatus status = ApplicationStatus.APPLIED;

    @Column(name = "notes", length = 2000)
    private String notes;

    @Column(name = "cover_letter_content", columnDefinition = "TEXT")
    private String coverLetterContent;

    @Column(name = "resume_document_id")
    private Long resumeDocumentId;

    @Column(name = "form_version_id")
    private Long formVersionId;

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "form_snapshot", nullable = false, columnDefinition = "jsonb default '{}'::jsonb")
    @Builder.Default
    private JsonNode formSnapshot = JsonNodeFactory.instance.objectNode();

    @Column(name = "form_answers_json", columnDefinition = "TEXT")
    private String formAnswersJson;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "candidate_name_snapshot", length = 200)
    private String candidateNameSnapshot;

    @Column(name = "candidate_email_snapshot", length = 255)
    private String candidateEmailSnapshot;

    @Column(name = "candidate_phone_snapshot", length = 50)
    private String candidatePhoneSnapshot;

    @Column(name = "assigned_recruiter_id")
    private Long assignedRecruiterId;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "assigned_by_user_id")
    private Long assignedByUserId;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_recruiter_id", insertable = false, updatable = false)
    private User assignedRecruiter;

    @Column(name = "assigned_hiring_manager_id")
    private Long assignedHiringManagerId;

    @Column(name = "hiring_manager_assigned_at")
    private LocalDateTime hiringManagerAssignedAt;

    @Column(name = "hiring_manager_assigned_by_id")
    private Long hiringManagerAssignedById;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_hiring_manager_id", insertable = false, updatable = false)
    private User assignedHiringManager;

    @Column(name = "candidate_tags", length = 500)
    private String candidateTags;

    @Column(name = "next_action", length = 255)
    private String nextAction;

    @Column(name = "next_action_due_at")
    private LocalDateTime nextActionDueAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "application", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<ApplicationStatusHistory> statusHistory = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "application", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<CandidateEvaluation> evaluations = new java.util.ArrayList<>();

    @Column(name = "created_at", nullable = true, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = true)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        // Keep the form snapshot in the existing lifecycle callback.
        if (formSnapshot == null) formSnapshot = JsonNodeFactory.instance.objectNode();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = ApplicationStatus.APPLIED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
