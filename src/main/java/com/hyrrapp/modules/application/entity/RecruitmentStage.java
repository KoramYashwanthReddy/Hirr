package com.hyrrapp.modules.application.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "recruitment_stages",
        indexes = {
                @Index(name = "idx_recruitment_stages_company", columnList = "company_id, is_active"),
                @Index(name = "idx_recruitment_stages_job", columnList = "job_id, is_active"),
                @Index(name = "idx_recruitment_stages_code", columnList = "stage_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "stage_code", nullable = false, length = 50)
    private String stageCode;

    @Column(name = "stage_name", nullable = false, length = 100)
    private String stageName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_terminal", nullable = false)
    @Builder.Default
    private Boolean isTerminal = false;

    @Column(name = "color_code", length = 20)
    @Builder.Default
    private String colorCode = "#4F46E5";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isActive == null) this.isActive = true;
        if (this.isTerminal == null) this.isTerminal = false;
        if (this.displayOrder == null) this.displayOrder = 0;
        if (this.colorCode == null) this.colorCode = "#4F46E5";
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
