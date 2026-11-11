package com.hyrrapp.modules.screening.entity;

import com.hyrrapp.modules.screening.model.ScreeningClassification;
import com.hyrrapp.modules.screening.model.ScreeningStatus;
import com.hyrrapp.modules.screening.model.ScreeningSubjectType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "account_screening_cases",
        indexes = {
                @Index(name = "idx_screen_cases_ref", columnList = "screening_reference", unique = true),
                @Index(name = "idx_screen_cases_company", columnList = "company_id"),
                @Index(name = "idx_screen_cases_subject", columnList = "subject_type, subject_id"),
                @Index(name = "idx_screen_cases_email", columnList = "subject_email"),
                @Index(name = "idx_screen_cases_domain", columnList = "normalized_domain"),
                @Index(name = "idx_screen_cases_referral", columnList = "referral_id"),
                @Index(name = "idx_screen_cases_class", columnList = "overall_classification")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountScreeningCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "screening_reference", nullable = false, unique = true, length = 64)
    private String screeningReference;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 50)
    @Builder.Default
    private ScreeningSubjectType subjectType = ScreeningSubjectType.ACCOUNT;

    @Column(name = "subject_id")
    private Long subjectId;

    @Column(name = "subject_email", length = 255)
    private String subjectEmail;

    @Column(name = "normalized_domain", length = 255)
    private String normalizedDomain;

    @Column(name = "referral_id")
    private Long referralId;

    @Enumerated(EnumType.STRING)
    @Column(name = "screening_status", nullable = false, length = 50)
    @Builder.Default
    private ScreeningStatus screeningStatus = ScreeningStatus.COMPLETED;

    @Enumerated(EnumType.STRING)
    @Column(name = "overall_classification", nullable = false, length = 50)
    @Builder.Default
    private ScreeningClassification overallClassification = ScreeningClassification.CLEAR;

    @Column(name = "screened_at", nullable = false)
    @Builder.Default
    private LocalDateTime screenedAt = LocalDateTime.now();

    @Column(name = "rule_version", nullable = false, length = 50)
    @Builder.Default
    private String ruleVersion = "v1.0.0";

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "total_findings_count")
    @Builder.Default
    private Integer totalFindingsCount = 0;

    @Column(name = "summary_outcome", columnDefinition = "TEXT")
    private String summaryOutcome;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "screeningCase", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ScreeningFindingEntity> findings = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.screenedAt == null) {
            this.screenedAt = LocalDateTime.now();
        }
        if (this.screeningReference == null || this.screeningReference.isBlank()) {
            this.screeningReference = "ASC-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

