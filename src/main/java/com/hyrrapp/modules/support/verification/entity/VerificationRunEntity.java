package com.hyrrapp.modules.support.verification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
@Entity
@Table(name = "iam_verification_runs")
public class VerificationRunEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "run_id", nullable = false, unique = true, length = 64) private String runId;
    @Column(name = "environment_id", nullable = false, length = 80) private String environmentId;
    @Column(name = "profile", nullable = false, length = 80) private String profile;
    @Column(name = "status", nullable = false, length = 32) private String status;
    @Column(name = "triggered_by", nullable = false, length = 160) private String triggeredBy;
    @Column(name = "summary", nullable = false, length = 1000) private String summary;
    @Column(name = "checks_json", nullable = false, columnDefinition = "TEXT") private String checksJson;
    @Column(name = "started_at", nullable = false) private Instant startedAt;
    @Column(name = "completed_at", nullable = false) private Instant completedAt;
}
