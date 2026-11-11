package com.hyrrapp.modules.fraudgovernance.entity;

import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fraud_rule_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private FraudRuleDefinitionEntity ruleDefinition;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "parent_version_id")
    private Long parentVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RuleStatus status = RuleStatus.DRAFT;

    @Column(name = "config_json", nullable = false, columnDefinition = "TEXT")
    private String configJson;

    @Column(name = "change_summary", nullable = false, length = 255)
    private String changeSummary;

    @Column(name = "change_rationale", columnDefinition = "TEXT")
    private String changeRationale;

    @Column(name = "author_user_id", nullable = false)
    private Long authorUserId;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "ruleVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudRuleApprovalEntity> approvals = new ArrayList<>();

    @OneToMany(mappedBy = "ruleVersion", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudRuleValidationRunEntity> validationRuns = new ArrayList<>();
}

