package com.hyrrapp.jobs.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Authoritative Aggregate Root for HirrApp Job Postings.
 * Enforces single-writer data ownership, scalar tenant boundaries,
 * and optimistic locking for concurrency safety.
 */
@Entity
@Table(name = "job_postings", indexes = {
        @Index(name = "idx_job_company", columnList = "company_id"),
        @Index(name = "idx_job_status", columnList = "status"),
        @Index(name = "idx_job_public_status", columnList = "is_public, status"),
        @Index(name = "idx_job_recruiter", columnList = "recruiter_id"),
        @Index(name = "idx_job_created", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Authoritative tenant boundary: owning company identifier (scalar).
     */
    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "workspace_id")
    private Long workspaceId;

    /**
     * Creator or assigned recruiter identifier (scalar).
     */
    @Column(name = "recruiter_id", nullable = false)
    private Long recruiterId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String department;

    @Column(length = 150)
    private String location;

    @Column(name = "employment_type", length = 50)
    private String employmentType; // FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, REMOTE

    @Column(name = "workplace_type", length = 50)
    private String workplaceType; // ON_SITE, HYBRID, REMOTE

    @Column(name = "experience_level", length = 50)
    private String experienceLevel;

    @Column(name = "min_salary", precision = 12, scale = 2)
    private BigDecimal minSalary;

    @Column(name = "max_salary", precision = 12, scale = 2)
    private BigDecimal maxSalary;

    @Column(length = 10)
    private String currency;

    @Column(name = "skills_required", length = 1000)
    private String skillsRequired;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private JobPostingStatus status = JobPostingStatus.DRAFT;

    @Column(name = "is_public", nullable = false)
    @Builder.Default
    private Boolean isPublic = false;

    @Column(name = "application_count", nullable = false)
    @Builder.Default
    private Integer applicationCount = 0;

    @Column(name = "views_count", nullable = false)
    @Builder.Default
    private Integer viewsCount = 0;

    /**
     * Integration reference to Dynamic Job Form Engine (Module 43).
     */
    @Column(name = "dynamic_form_id")
    private Long dynamicFormId;

    @Column(name = "form_version")
    private Integer formVersion;

    @Column(name = "application_deadline")
    private Instant applicationDeadline;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Concurrency control: Optimistic locking version field.
     * Prevents lost updates when concurrent modifications occur.
     */
    @Version
    @Column(nullable = false)
    private Long version;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (status == null) {
            status = JobPostingStatus.DRAFT;
        }
        if (applicationCount == null) {
            applicationCount = 0;
        }
        if (viewsCount == null) {
            viewsCount = 0;
        }
        if (isPublic == null) {
            isPublic = status.isPubliclyDiscoverable();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
        isPublic = status.isPubliclyDiscoverable();
    }
}
