package com.hyrrapp.modules.jobs.form.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Top-level application form container.
 * Can be linked directly to a specific job requisition or configured as a reusable template.
 */
@Entity
@Table(
        name = "job_forms",
        indexes = {
                @Index(name = "idx_job_forms_company_id", columnList = "company_id"),
                @Index(name = "idx_job_forms_job_id", columnList = "job_id"),
                @Index(name = "idx_job_forms_is_template", columnList = "is_template")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobForm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    @Builder.Default
    @Column(name = "is_template", nullable = false)
    private Boolean isTemplate = false;

    @Column(name = "template_category", length = 50)
    private String templateCategory;

    @Builder.Default
    @Column(name = "current_draft_version", nullable = false)
    private Integer currentDraftVersion = 1;

    @Column(name = "published_version")
    private Integer publishedVersion;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.currentDraftVersion == null) {
            this.currentDraftVersion = 1;
        }
        if (this.isTemplate == null) {
            this.isTemplate = false;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
