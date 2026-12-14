package com.hyrrapp.jobs.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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
        @Index(name = "idx_job_recruiter", columnList = "assigned_recruiter_id"),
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

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "form_schema", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private JsonNode formSchema = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "screening_config", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private JsonNode screeningConfig = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "distribution_config", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private JsonNode distributionConfig = JsonNodeFactory.instance.objectNode();

    @JsonIgnore
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private JsonNode metadata = JsonNodeFactory.instance.objectNode();

    /**
     * Creator or assigned recruiter identifier (scalar).
     */
    @Column(name = "assigned_recruiter_id", nullable = false)
    private Long recruiterId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(length = 100)
    private String department;

    @Column(length = 255)
    private String location;

    @Column(name = "employment_type", length = 100)
    private String employmentType; // FULL_TIME, PART_TIME, CONTRACT, INTERNSHIP, REMOTE

    @Column(name = "workplace_type", length = 50)
    private String workplaceType; // ON_SITE, HYBRID, REMOTE

    @Column(name = "experience_level", length = 100)
    private String experienceLevel;

    @Column(name = "salary_min", precision = 15, scale = 2)
    private BigDecimal minSalary;

    @Column(name = "salary_max", precision = 15, scale = 2)
    private BigDecimal maxSalary;

    @Column(length = 10)
    private String currency;

    @Column(name = "required_skills", length = 2000)
    private String skillsRequired;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private JobPostingStatus status = JobPostingStatus.DRAFT;

    @Column(name = "is_public", nullable = false)
    @Builder.Default
    private Boolean isPublic = false;

    @Column(name = "applications_count", nullable = false)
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
        if (formSchema == null) formSchema = JsonNodeFactory.instance.objectNode();
        if (screeningConfig == null) screeningConfig = JsonNodeFactory.instance.objectNode();
        if (distributionConfig == null) distributionConfig = JsonNodeFactory.instance.objectNode();
        if (metadata == null) metadata = JsonNodeFactory.instance.objectNode();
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
