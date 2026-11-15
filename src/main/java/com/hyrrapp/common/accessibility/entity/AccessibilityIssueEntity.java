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
@Table(name = "app_accessibility_issues")
public class AccessibilityIssueEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "issue_id", nullable = false, unique = true, length = 64)
    private String issueId;

    @Column(name = "evaluation_id", length = 64)
    private String evaluationId;

    @Column(name = "rule_id", nullable = false, length = 64)
    private String ruleId;

    @Column(name = "wcag_criterion", nullable = false, length = 32)
    private String wcagCriterion;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MAJOR"; // CRITICAL, MAJOR, MINOR, INFO

    @Column(name = "component_name", nullable = false, length = 128)
    private String componentName;

    @Column(name = "page_url", nullable = false, length = 255)
    private String pageUrl;

    @Column(name = "dom_selector", length = 255)
    private String domSelector;

    @Column(name = "issue_description", nullable = false, length = 1000)
    private String issueDescription;

    @Column(name = "remediation_guidance", length = 1000)
    private String remediationGuidance;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN"; // OPEN, IN_REMEDIATION, RESOLVED, VERIFIED, WAIVED

    @Column(name = "reported_by", nullable = false, length = 128)
    private String reportedBy;

    @Column(name = "assigned_to", length = 128)
    private String assignedTo;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

