package com.hyrrapp.modules.support.incident.review.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "review_findings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rf_ref", columnNames = {"finding_reference"})
        },
        indexes = {
                @Index(name = "idx_rf_ref", columnList = "finding_reference"),
                @Index(name = "idx_rf_review_id", columnList = "review_id"),
                @Index(name = "idx_rf_type", columnList = "finding_type"),
                @Index(name = "idx_rf_category", columnList = "category"),
                @Index(name = "idx_rf_status", columnList = "verification_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_reference", nullable = false, unique = true, length = 64)
    private String findingReference;

    @Column(name = "review_id", nullable = false)
    private Long reviewId;

    @Column(name = "review_reference", length = 64)
    private String reviewReference;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "detailed_explanation", columnDefinition = "TEXT")
    private String detailedExplanation;

    @Column(name = "finding_type", nullable = false, length = 64)
    @Builder.Default
    private String findingType = "ROOT_CAUSE";

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "APPLICATION_DEFECT";

    @Column(name = "sequence_order")
    @Builder.Default
    private Integer sequenceOrder = 1;

    @Column(name = "confidence_level", nullable = false, length = 64)
    @Builder.Default
    private String confidenceLevel = "CONFIRMED";

    @Column(name = "verification_status", length = 64)
    @Builder.Default
    private String verificationStatus = "VERIFIED";

    @Column(name = "is_primary_root_cause")
    @Builder.Default
    private Boolean isPrimaryRootCause = false;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "identified_by_user_id", length = 64)
    private String identifiedByUserId;

    @Column(name = "identified_by_name", length = 255)
    private String identifiedByName;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Convenience aliases
    public String getCreatedByUserId() {
        return identifiedByUserId;
    }

    public void setCreatedByUserId(String id) {
        this.identifiedByUserId = id;
    }
}
