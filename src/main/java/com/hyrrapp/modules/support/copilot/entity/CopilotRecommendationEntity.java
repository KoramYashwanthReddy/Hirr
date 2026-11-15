package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_recommendations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotRecommendationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_id", nullable = false, unique = true, length = 64)
    private String recommendationId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "suggested_action", nullable = false, columnDefinition = "TEXT")
    private String suggestedAction;

    @Column(name = "relevance_explanation", nullable = false, columnDefinition = "TEXT")
    private String relevanceExplanation;

    @Column(name = "evidence_type", nullable = false, length = 64)
    private String evidenceType; // DOCUMENTED_PROCEDURE, SIMILAR_HISTORICAL_CASE, VERIFIED_FINDING, MODEL_HYPOTHESIS

    @Column(name = "evidence_strength", nullable = false, length = 32)
    private String evidenceStrength; // HIGH, MEDIUM, LOW, INSUFFICIENT_EVIDENCE

    @Column(name = "source_references_json", nullable = false, columnDefinition = "TEXT")
    private String sourceReferencesJson;

    @Column(name = "source_version", length = 64)
    private String sourceVersion;

    @Column(name = "applicable_conditions", columnDefinition = "TEXT")
    private String applicableConditions;

    @Column(name = "expected_result", columnDefinition = "TEXT")
    private String expectedResult;

    @Column(name = "verification_steps", columnDefinition = "TEXT")
    private String verificationSteps;

    @Column(name = "known_limitations", columnDefinition = "TEXT")
    private String knownLimitations;

    @Column(name = "is_destructive", nullable = false)
    @Builder.Default
    private boolean destructive = false;

    @Column(name = "agent_decision", nullable = false, length = 32)
    @Builder.Default
    private String agentDecision = "PENDING"; // PENDING, ACCEPTED, REJECTED

    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

