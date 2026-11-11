package com.hyrrapp.modules.referral.completeness.entity;

import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleOutcome;
import com.hyrrapp.modules.referral.completeness.model.CompletenessRuleSeverity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "referral_resume_validation_rule_results")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralResumeValidationRuleResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "validation_id", nullable = false)
    private Long validationId;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Column(name = "rule_name", nullable = false, length = 128)
    private String ruleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private CompletenessRuleSeverity severity = CompletenessRuleSeverity.BLOCKING;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 32)
    @Builder.Default
    private CompletenessRuleOutcome outcome = CompletenessRuleOutcome.UNKNOWN;

    @Column(name = "field_name", length = 64)
    private String fieldName;

    @Column(name = "remediation_guidance", columnDefinition = "TEXT")
    private String remediationGuidance;

    @Column(name = "actual_value", columnDefinition = "TEXT")
    private String actualValue;

    @Column(name = "expected_condition", columnDefinition = "TEXT")
    private String expectedCondition;

    @Column(name = "evaluated_at", nullable = false)
    private LocalDateTime evaluatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.evaluatedAt == null) {
            this.evaluatedAt = LocalDateTime.now();
        }
    }
}

