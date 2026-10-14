package com.hyrrapp.modules.featureflag.entity;

import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "feature_evaluation_events", indexes = {
        @Index(name = "idx_eval_events_evaluated_at", columnList = "evaluated_at"),
        @Index(name = "idx_eval_events_feature_date", columnList = "feature_key, evaluated_at"),
        @Index(name = "idx_eval_events_env_date", columnList = "environment_key, evaluated_at"),
        @Index(name = "idx_eval_events_company_date", columnList = "company_id, evaluated_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureEvaluationEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feature_flag_id")
    private FeatureFlag featureFlag;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "environment_id")
    private Long environmentId;

    @Column(name = "environment_key", nullable = false, length = 50)
    private String environmentKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20)
    private EvaluationOutcome outcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_code", nullable = false, length = 50)
    private EvaluationReasonCode reasonCode;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "latency_ms", nullable = false)
    @Builder.Default
    private long latencyMs = 0L;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "rollout_id")
    private Long rolloutId;

    @Column(name = "rollout_percentage")
    private Integer rolloutPercentage;

    @Column(name = "matched_rule_id")
    private Long matchedRuleId;

    @Column(name = "evaluated_at", nullable = false)
    @Builder.Default
    private Instant evaluatedAt = Instant.now();

    @PrePersist
    public void prePersist() {
        if (this.eventId == null || this.eventId.isBlank()) {
            this.eventId = java.util.UUID.randomUUID().toString();
        }
        if (this.evaluatedAt == null) {
            this.evaluatedAt = Instant.now();
        }
    }
}
