package com.hyrrapp.common.continuity.entity;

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
@Table(name = "app_continuity_bia_functions")
public class ContinuityBiaFunctionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "function_key", nullable = false, unique = true, length = 64)
    private String functionKey;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "tier", nullable = false, length = 32)
    private String tier; // TIER_0, TIER_1, TIER_2, TIER_3

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "failure_impact", nullable = false, length = 500)
    private String failureImpact;

    @Column(name = "upstream_dependencies", length = 255)
    private String upstreamDependencies;

    @Column(name = "downstream_dependencies", length = 255)
    private String downstreamDependencies;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
