package com.hyrrapp.modules.jobs.form.entity;

import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable versioned snapshot of a job application form schema.
 * Preserves candidate application compatibility across schema modifications.
 */
@Entity
@Table(
        name = "job_form_versions",
        indexes = {
                @Index(name = "idx_job_form_versions_form_ver", columnList = "form_id, version_number", unique = true),
                @Index(name = "idx_job_form_versions_status", columnList = "form_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobFormVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "form_id", nullable = false)
    private Long formId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private JobFormVersionStatus status;

    /**
     * Serialized JSON array of JobFormFieldDto.
     */
    @Column(name = "schema_json", columnDefinition = "TEXT", length = 30000)
    private String schemaJson;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "published_by", length = 100)
    private String publishedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = JobFormVersionStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
