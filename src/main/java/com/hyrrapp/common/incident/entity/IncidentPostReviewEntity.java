package com.hyrrapp.common.incident.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_incident_post_reviews")
public class IncidentPostReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "review_id", nullable = false, unique = true, length = 64)
    private String reviewId;

    @Column(name = "incident_reference", nullable = false, unique = true, length = 64)
    private String incidentReference;

    @Column(name = "root_cause_analysis", nullable = false, columnDefinition = "TEXT")
    private String rootCauseAnalysis;

    @Column(name = "detection_effectiveness", columnDefinition = "TEXT")
    private String detectionEffectiveness;

    @Column(name = "response_effectiveness", columnDefinition = "TEXT")
    private String responseEffectiveness;

    @Column(name = "preventive_actions", columnDefinition = "TEXT")
    private String preventiveActions;

    @Column(name = "lessons_learned", columnDefinition = "TEXT")
    private String lessonsLearned;

    @Column(name = "lead_reviewer", nullable = false, length = 128)
    private String leadReviewer;

    @Column(name = "completed_at", nullable = false)
    @Builder.Default
    private Instant completedAt = Instant.now();
}

