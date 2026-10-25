package com.hyrrapp.modules.application.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "candidate_evaluations",
        indexes = {
                @Index(name = "idx_candidate_evaluations_app", columnList = "application_id"),
                @Index(name = "idx_candidate_evaluations_reviewer", columnList = "reviewer_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false)
    private User reviewer;

    @Column(name = "reviewer_name", length = 150)
    private String reviewerName;

    @Column(name = "reviewer_email", length = 150)
    private String reviewerEmail;

    @Column(name = "stage", nullable = false, length = 50)
    private String stage;

    @Column(name = "rating")
    private Integer rating;

    @Column(name = "recommendation", length = 50)
    private String recommendation;

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "technical_score")
    private Integer technicalScore;

    @Column(name = "cultural_score")
    private Integer culturalScore;

    @Column(name = "strengths", columnDefinition = "TEXT")
    private String strengths;

    @Column(name = "weaknesses", columnDefinition = "TEXT")
    private String weaknesses;

    @Column(name = "is_confidential", nullable = false)
    @Builder.Default
    private Boolean isConfidential = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isConfidential == null) this.isConfidential = true;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
