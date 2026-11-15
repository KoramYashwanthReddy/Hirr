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
@Table(name = "app_continuity_readiness_checks")
public class ContinuityReadinessCheckEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "check_id", nullable = false, unique = true, length = 64)
    private String checkId;

    @Column(name = "check_key", nullable = false, unique = true, length = 64)
    private String checkKey;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "check_name", nullable = false, length = 255)
    private String checkName;

    @Column(name = "is_blocker", nullable = false)
    @Builder.Default
    private Boolean isBlocker = true;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PASS"; // PASS, FAIL, PENDING, WAIVED

    @Column(name = "verification_command", length = 255)
    private String verificationCommand;

    @Column(name = "last_evaluated_at", nullable = false)
    @Builder.Default
    private Instant lastEvaluatedAt = Instant.now();

    @Column(name = "evaluated_by", nullable = false, length = 128)
    @Builder.Default
    private String evaluatedBy = "system";

    @Column(name = "failure_details", length = 500)
    private String failureDetails;
}
