package com.hyrrapp.common.slo.entity;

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
@Table(name = "app_slo_indicators")
public class SliDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sli_id", nullable = false, unique = true, length = 64)
    private String sliId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "workflow", nullable = false, length = 64)
    private String workflow; // AUTH_LOGIN, JOB_SEARCH, CANDIDATE_APPLY, etc.

    @Column(name = "measurement_type", nullable = false, length = 32)
    @Builder.Default
    private String measurementType = "AVAILABILITY"; // AVAILABILITY, LATENCY_P95, CORRECTNESS, FRESHNESS_BACKLOG

    @Column(name = "numerator_source", nullable = false, length = 255)
    private String numeratorSource;

    @Column(name = "denominator_source", nullable = false, length = 255)
    private String denominatorSource;

    @Column(name = "success_criteria", nullable = false, length = 500)
    private String successCriteria;

    @Column(name = "target_unit", nullable = false, length = 32)
    @Builder.Default
    private String targetUnit = "PERCENTAGE"; // PERCENTAGE, MILLISECONDS, COUNT

    @Column(name = "aggregation_interval_seconds", nullable = false)
    @Builder.Default
    private Integer aggregationIntervalSeconds = 300;

    @Column(name = "owner_team", nullable = false, length = 128)
    @Builder.Default
    private String ownerTeam = "SRE_PLATFORM";

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "provenance", nullable = false, length = 255)
    @Builder.Default
    private String provenance = "SYSTEM_CORE";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

