package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_relationship_health_assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelationshipHealthAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 64)
    private String assessmentId;

    @Column(name = "relationship_id", nullable = false, length = 64)
    private String relationshipId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "health_status", nullable = false, length = 32)
    private String healthStatus; // HEALTHY, NEEDS_ATTENTION, AT_RISK, CRITICAL, UNKNOWN

    @Column(name = "assessment_source", nullable = false, length = 32)
    @Builder.Default
    private String assessmentSource = "MANUAL"; // MANUAL, RULE_DERIVED, SYSTEM_AGGREGATED

    @Column(name = "assessment_summary", nullable = false, columnDefinition = "TEXT")
    private String assessmentSummary;

    @Column(name = "contributing_factors", columnDefinition = "TEXT")
    private String contributingFactors;

    @Column(name = "recommended_follow_up", columnDefinition = "TEXT")
    private String recommendedFollowUp;

    @Column(name = "assessed_by_id", nullable = false)
    private Long assessedById;

    @Column(name = "assessed_by_name", nullable = false, length = 128)
    private String assessedByName;

    @Column(name = "assessed_at", nullable = false)
    @Builder.Default
    private LocalDateTime assessedAt = LocalDateTime.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

