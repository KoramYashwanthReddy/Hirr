package com.hyrrapp.modules.support.audit.platform.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_audit_detection_rules", indexes = {
        @Index(name = "idx_sadr_rule_id", columnList = "ruleId"),
        @Index(name = "idx_sadr_category", columnList = "ruleCategory")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAuditDetectionRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    @Column(name = "rule_name", nullable = false, length = 128)
    private String ruleName;

    @Column(name = "rule_category", nullable = false, length = 64)
    private String ruleCategory;

    @Column(name = "threshold", nullable = false)
    @Builder.Default
    private Integer threshold = 5;

    @Column(name = "window_minutes", nullable = false)
    @Builder.Default
    private Integer windowMinutes = 15;

    @Column(name = "applicable_events", nullable = false, length = 255)
    private String applicableEvents;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM"; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

