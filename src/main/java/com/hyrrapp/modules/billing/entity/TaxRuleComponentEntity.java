package com.hyrrapp.modules.billing.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_tax_rule_components",
        indexes = {
                @Index(name = "idx_tax_components_rule", columnList = "rule_id, calculation_order")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxRuleComponentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    @JsonIgnore
    private TaxRuleEntity rule;

    @Column(name = "component_name", nullable = false, length = 100)
    private String componentName;

    @Column(name = "rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal rate;

    @Column(name = "is_compound", nullable = false)
    @Builder.Default
    private Boolean isCompound = false;

    @Column(name = "calculation_order", nullable = false)
    @Builder.Default
    private Integer calculationOrder = 1;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
