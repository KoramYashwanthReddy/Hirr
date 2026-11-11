package com.hyrrapp.modules.fraudgovernance.entity;

import com.hyrrapp.modules.fraudgovernance.model.ActivationType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_rule_activations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRuleActivationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private FraudRuleDefinitionEntity ruleDefinition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_version_id", nullable = false)
    private FraudRuleVersionEntity ruleVersion;

    @Column(name = "previous_version_id")
    private Long previousVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "activation_type", nullable = false, length = 32)
    @Builder.Default
    private ActivationType activationType = ActivationType.ACTIVATION;

    @Column(name = "activated_by_user_id", nullable = false)
    private Long activatedByUserId;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @CreationTimestamp
    @Column(name = "activated_at", nullable = false, updatable = false)
    private LocalDateTime activatedAt;
}

