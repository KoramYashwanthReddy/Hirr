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
@Table(name = "app_incident_breach_assessments")
public class IncidentBreachAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 64)
    private String assessmentId;

    @Column(name = "incident_reference", nullable = false, unique = true, length = 64)
    private String incidentReference;

    @Column(name = "breach_status", nullable = false, length = 32)
    @Builder.Default
    private String breachStatus = "BREACH_SUSPECTED";

    @Column(name = "affected_data_categories", columnDefinition = "TEXT")
    private String affectedDataCategories;

    @Column(name = "estimated_accounts_affected")
    @Builder.Default
    private Integer estimatedAccountsAffected = 0;

    @Column(name = "affected_tenant_ids", columnDefinition = "TEXT")
    private String affectedTenantIds;

    @Column(name = "exposure_mechanism", columnDefinition = "TEXT")
    private String exposureMechanism;

    @Column(name = "exfiltration_confirmed")
    @Builder.Default
    private Boolean exfiltrationConfirmed = false;

    @Column(name = "potential_consequences", columnDefinition = "TEXT")
    private String potentialConsequences;

    @Column(name = "assessed_by", nullable = false, length = 128)
    private String assessedBy;

    @Column(name = "assessment_timestamp", nullable = false)
    @Builder.Default
    private Instant assessmentTimestamp = Instant.now();

    @Column(name = "mitigating_controls", columnDefinition = "TEXT")
    private String mitigatingControls;

    @Column(name = "notification_review_required")
    @Builder.Default
    private Boolean notificationReviewRequired = true;
}

