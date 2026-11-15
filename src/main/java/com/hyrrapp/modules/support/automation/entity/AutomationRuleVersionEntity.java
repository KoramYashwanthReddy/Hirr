package com.hyrrapp.modules.support.automation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "aut_rule_versions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRuleVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, unique = true, length = 64)
    private String versionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", referencedColumnName = "rule_id", nullable = false)
    private AutomationRuleEntity rule;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "trigger_type", nullable = false, length = 64)
    private String triggerType;

    @Column(name = "conditions_json", nullable = false, columnDefinition = "TEXT")
    private String conditionsJson;

    @Column(name = "actions_json", nullable = false, columnDefinition = "TEXT")
    private String actionsJson;

    @Column(name = "conflict_policy", nullable = false, length = 64)
    private String conflictPolicy;

    @Column(name = "published_by_id", nullable = false)
    private Long publishedById;

    @Column(name = "published_by_name", nullable = false, length = 128)
    private String publishedByName;

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    @Column(name = "changelog_summary", columnDefinition = "TEXT")
    private String changelogSummary;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

