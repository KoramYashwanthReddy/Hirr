package com.hyrrapp.common.loadrecovery.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_chaos_injections")
public class SupportChaosInjectionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "injection_id", nullable = false, unique = true, length = 64)
    private String injectionId;

    @Column(name = "experiment_id", nullable = false, length = 64)
    private String experimentId;

    @Column(name = "target_component", nullable = false, length = 128)
    private String targetComponent;

    @Column(name = "failure_type", nullable = false, length = 64)
    private String failureType;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "observed_impact", columnDefinition = "TEXT")
    private String observedImpact;

    @Column(name = "recovery_behavior", columnDefinition = "TEXT")
    private String recoveryBehavior;

    @Column(name = "data_integrity_verified", nullable = false)
    private Boolean dataIntegrityVerified;

    @Column(name = "injected_at", nullable = false)
    private OffsetDateTime injectedAt;
}

