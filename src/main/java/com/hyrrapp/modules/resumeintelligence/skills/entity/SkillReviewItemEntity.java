package com.hyrrapp.modules.resumeintelligence.skills.entity;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "skill_review_items",
        indexes = {
                @Index(name = "idx_skill_review_status", columnList = "status"),
                @Index(name = "idx_skill_review_norm_term", columnList = "normalized_term"),
                @Index(name = "idx_skill_review_candidate", columnList = "candidate_id"),
                @Index(name = "idx_skill_review_doc", columnList = "document_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SkillReviewItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "term", nullable = false, length = 150)
    private String term;

    @Column(name = "normalized_term", nullable = false, length = 150)
    private String normalizedTerm;

    @Column(name = "source_type", nullable = false, length = 50)
    @Builder.Default
    private String sourceType = "RESUME_EXTRACTION";

    @Column(name = "document_id")
    private Long documentId;

    @Column(name = "candidate_id")
    private Long candidateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_type", nullable = false, length = 50)
    private SkillReviewType reviewType;

    @Column(name = "suggested_skill_ids", length = 255)
    private String suggestedSkillIds;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private SkillReviewStatus status = SkillReviewStatus.PENDING;

    @Column(name = "resolved_skill_id")
    private Long resolvedSkillId;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = SkillReviewStatus.PENDING;
        }
        if (this.normalizedTerm == null && this.term != null) {
            this.normalizedTerm = this.term.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }
}

