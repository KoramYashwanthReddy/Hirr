package com.hyrrapp.common.delivery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_deployment_verifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportDeploymentVerificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "verification_id", nullable = false, unique = true, length = 64)
    private String verificationId;

    @Column(name = "deployment_id", nullable = false, length = 64)
    private String deploymentId;

    @Column(name = "health_check_passed", nullable = false)
    private Boolean healthCheckPassed;

    @Column(name = "database_connectivity_passed", nullable = false)
    private Boolean databaseConnectivityPassed;

    @Column(name = "smoke_tests_passed", nullable = false)
    private Boolean smokeTestsPassed;

    @Column(name = "latency_p95_ms", nullable = false)
    private Double latencyP95Ms;

    @Column(name = "error_rate_percent", nullable = false)
    private Double errorRatePercent;

    @Column(name = "verified_at", nullable = false)
    private OffsetDateTime verifiedAt;

    @Column(name = "diagnostic_log", length = 2000)
    private String diagnosticLog;

    @PrePersist
    public void prePersist() {
        if (verifiedAt == null) verifiedAt = OffsetDateTime.now();
        if (healthCheckPassed == null) healthCheckPassed = true;
        if (databaseConnectivityPassed == null) databaseConnectivityPassed = true;
        if (smokeTestsPassed == null) smokeTestsPassed = true;
    }
}

