package com.hyrrapp.modules.fraudgovernance.entity;

import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fraud_rule_definitions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleDefinitionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, unique = true, length = 64)
    private String ruleCode;

    @Column(name = "rule_name", nullable = false, length = 255)
    private String ruleName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private RuleCategory category;

    @Column(name = "source_module", nullable = false, length = 32)
    private String sourceModule;

    @Column(name = "owner_team", nullable = false, length = 128)
    @Builder.Default
    private String ownerTeam = "FRAUD_OPERATIONS";

    @Column(name = "platform_wide", nullable = false)
    @Builder.Default
    private Boolean platformWide = true;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "current_active_version_id")
    private Long currentActiveVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private RuleStatus status = RuleStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "ruleDefinition", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FraudRuleVersionEntity> versions = new ArrayList<>();
}

