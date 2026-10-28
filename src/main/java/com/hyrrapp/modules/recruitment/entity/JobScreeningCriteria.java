package com.hyrrapp.modules.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "job_screening_criteria",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_job_screening_criteria_job_version", columnNames = {"job_id", "version"})
        },
        indexes = {
                @Index(name = "idx_jsc_job_id", columnList = "job_id"),
                @Index(name = "idx_jsc_company_id", columnList = "company_id"),
                @Index(name = "idx_jsc_job_active", columnList = "job_id, is_active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobScreeningCriteria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Column(name = "minimum_passing_score", precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal minimumPassingScore = BigDecimal.valueOf(70.0);

    @Column(name = "is_weighted", nullable = false)
    @Builder.Default
    private Boolean isWeighted = true;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "criteria", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<JobScreeningCriterionItem> items = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.version == null) this.version = 1;
        if (this.minimumPassingScore == null) this.minimumPassingScore = BigDecimal.valueOf(70.0);
        if (this.isWeighted == null) this.isWeighted = true;
        if (this.isActive == null) this.isActive = true;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
