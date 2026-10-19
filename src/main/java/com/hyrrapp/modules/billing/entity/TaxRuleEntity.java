package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "billing_tax_rules",
        indexes = {
                @Index(name = "idx_tax_rules_lookup", columnList = "jurisdiction_code, category_code, status, effective_from"),
                @Index(name = "idx_tax_rules_priority", columnList = "priority")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_identifier", nullable = false, unique = true, length = 100)
    private String ruleIdentifier;

    @Column(name = "jurisdiction_code", nullable = false, length = 50)
    private String jurisdictionCode;

    @Column(name = "category_code", nullable = false, length = 50)
    private String categoryCode;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "pricing_mode", nullable = false, length = 30)
    @Builder.Default
    private TaxPricingMode pricingMode = TaxPricingMode.TAX_EXCLUSIVE;

    @Column(name = "total_tax_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal totalTaxRate;

    @Column(name = "rounding_mode", nullable = false, length = 30)
    @Builder.Default
    private String roundingMode = "HALF_UP";

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private TaxRuleStatus status = TaxRuleStatus.PUBLISHED;

    @Column(name = "exemption_eligible", nullable = false)
    @Builder.Default
    private Boolean exemptionEligible = true;

    @Column(name = "reverse_charge_eligible", nullable = false)
    @Builder.Default
    private Boolean reverseChargeEligible = false;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Integer priority = 100;

    @Column(name = "created_by", length = 150)
    @Builder.Default
    private String createdBy = "SYSTEM";

    @Column(name = "published_by", length = 150)
    @Builder.Default
    private String publishedBy = "SYSTEM";

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("calculationOrder ASC")
    @Builder.Default
    private List<TaxRuleComponentEntity> components = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
