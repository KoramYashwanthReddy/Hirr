package com.hyrrapp.modules.recruitment.fairhiring.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "fair_hiring_configurations",
        indexes = {
                @Index(name = "uq_fair_hiring_config_job", columnList = "job_id", unique = true),
                @Index(name = "idx_fair_hiring_config_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FairHiringConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "enabled", nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "masked_stages", nullable = false)
    @Builder.Default
    private String maskedStages = "APPLIED,SCREENING,SHORTLISTED";

    @Column(name = "masked_fields", nullable = false)
    @Builder.Default
    private String maskedFields = "NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD";

    @Column(name = "unmasked_roles", nullable = false)
    @Builder.Default
    private String unmaskedRoles = "ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN";

    @Column(name = "evaluation_required_before_reveal", nullable = false)
    @Builder.Default
    private boolean evaluationRequiredBeforeReveal = true;

    @Column(name = "reveal_permitted_stages", nullable = false)
    @Builder.Default
    private String revealPermittedStages = "INTERVIEW,OFFER,HIRED";

    @Column(name = "require_structured_criteria", nullable = false)
    @Builder.Default
    private boolean requireStructuredCriteria = true;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
