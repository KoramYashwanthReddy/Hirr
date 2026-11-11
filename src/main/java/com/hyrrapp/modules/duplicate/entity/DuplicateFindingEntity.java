package com.hyrrapp.modules.duplicate.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "duplicate_findings",
        indexes = {
                @Index(name = "idx_dup_findings_case", columnList = "case_id"),
                @Index(name = "idx_dup_findings_match", columnList = "match_id"),
                @Index(name = "idx_dup_findings_reason", columnList = "reason_code"),
                @Index(name = "idx_dup_findings_category", columnList = "evidence_category")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "match_id")
    private Long matchId;

    @Column(name = "reason_code", nullable = false, length = 100)
    private String reasonCode;

    @Column(name = "evidence_category", nullable = false, length = 50)
    private String evidenceCategory;

    @Column(name = "evidence_reference", length = 255)
    private String evidenceReference;

    @Column(name = "matching_method", nullable = false, length = 50)
    private String matchingMethod;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "confidence_contribution")
    @Builder.Default
    private Double confidenceContribution = 0.0;

    @Column(name = "algorithm_version", length = 50)
    @Builder.Default
    private String algorithmVersion = "v1.0.0";

    @Column(name = "detection_timestamp", nullable = false)
    private LocalDateTime detectionTimestamp;

    @PrePersist
    protected void onCreate() {
        if (this.detectionTimestamp == null) {
            this.detectionTimestamp = LocalDateTime.now();
        }
        if (this.algorithmVersion == null) {
            this.algorithmVersion = "v1.0.0";
        }
        if (this.confidenceContribution == null) {
            this.confidenceContribution = 0.0;
        }
    }
}

