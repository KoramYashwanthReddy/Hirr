package com.hyrrapp.modules.jobs.postlaunch.entity;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectPriority;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Enterprise defect management entity for Trusted Job Search (Module 50).
 */
@Entity
@Table(
        name = "trusted_job_search_defects",
        indexes = {
                @Index(name = "idx_tjsd_ref", columnList = "defect_ref", unique = true),
                @Index(name = "idx_tjsd_status", columnList = "status"),
                @Index(name = "idx_tjsd_severity", columnList = "severity"),
                @Index(name = "idx_tjsd_priority", columnList = "priority"),
                @Index(name = "idx_tjsd_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustedJobSearchDefectEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "defect_ref", nullable = false, unique = true, length = 50)
    private String defectRef;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", nullable = false, length = 4000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private DefectCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 30)
    private DefectSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 30)
    private DefectPriority priority;

    @Column(name = "affected_module", nullable = false, length = 100)
    private String affectedModule;

    @Column(name = "environment", nullable = false, length = 50)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "reproduction_steps", length = 2000)
    private String reproductionSteps;

    @Column(name = "expected_behavior", length = 1000)
    private String expectedBehavior;

    @Column(name = "actual_behavior", length = 1000)
    private String actualBehavior;

    @Column(name = "evidence_reference", length = 500)
    private String evidenceReference;

    @Column(name = "reporter_email", nullable = false, length = 150)
    private String reporterEmail;

    @Column(name = "assigned_to", length = 150)
    private String assignedTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private DefectStatus status = DefectStatus.OPEN;

    @Column(name = "resolution_details", length = 2000)
    private String resolutionDetails;

    @Column(name = "verification_notes", length = 1000)
    private String verificationNotes;

    @Column(name = "verified_by", length = 150)
    private String verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.status == null) this.status = DefectStatus.OPEN;
        if (this.environment == null) this.environment = "PRODUCTION";
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

