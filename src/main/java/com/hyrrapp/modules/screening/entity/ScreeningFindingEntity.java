package com.hyrrapp.modules.screening.entity;

import com.hyrrapp.modules.screening.model.EvidenceCategory;
import com.hyrrapp.modules.screening.model.ScreeningConfidence;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "account_screening_findings",
        indexes = {
                @Index(name = "idx_screen_findings_case", columnList = "case_id"),
                @Index(name = "idx_screen_findings_company", columnList = "company_id"),
                @Index(name = "idx_screen_findings_code", columnList = "reason_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScreeningFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id", nullable = false)
    private AccountScreeningCaseEntity screeningCase;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "reason_code", nullable = false, length = 100)
    private String reasonCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_category", nullable = false, length = 50)
    private EvidenceCategory evidenceCategory;

    @Column(name = "evidence_reference", length = 255)
    private String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidence_level", nullable = false, length = 50)
    @Builder.Default
    private ScreeningConfidence confidenceLevel = ScreeningConfidence.MEDIUM;

    @Column(name = "source_reference", length = 100)
    private String sourceReference;

    @Column(name = "rule_version", nullable = false, length = 50)
    @Builder.Default
    private String ruleVersion = "v1.0.0";

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime detectedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.detectedAt == null) {
            this.detectedAt = LocalDateTime.now();
        }
    }
}

