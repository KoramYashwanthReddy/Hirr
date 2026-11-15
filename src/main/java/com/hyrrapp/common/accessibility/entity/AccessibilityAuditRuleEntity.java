package com.hyrrapp.common.accessibility.entity;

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
@Table(name = "app_accessibility_audit_rules")
public class AccessibilityAuditRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false, unique = true, length = 64)
    private String ruleId;

    @Column(name = "wcag_criterion", nullable = false, length = 32)
    private String wcagCriterion;

    @Column(name = "wcag_level", nullable = false, length = 8)
    @Builder.Default
    private String wcagLevel = "AA";

    @Column(name = "wcag_principle", nullable = false, length = 32)
    private String wcagPrinciple; // PERCEIVABLE, OPERABLE, UNDERSTANDABLE, ROBUST

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "evaluation_type", nullable = false, length = 32)
    @Builder.Default
    private String evaluationType = "AUTOMATED"; // AUTOMATED, HYBRID, MANUAL_ASSISTIVE

    @Column(name = "target_element_selector", length = 255)
    private String targetElementSelector;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MAJOR"; // CRITICAL, MAJOR, MINOR, INFO

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

