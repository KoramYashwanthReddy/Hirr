package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_tax_jurisdictions",
        indexes = {
                @Index(name = "idx_tax_jurisdiction_country", columnList = "country_code, state_region_code"),
                @Index(name = "idx_tax_jurisdiction_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxJurisdictionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "jurisdiction_code", nullable = false, unique = true, length = 50)
    private String jurisdictionCode;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Column(name = "state_region_code", length = 20)
    private String stateRegionCode;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "jurisdiction_type", nullable = false, length = 50)
    @Builder.Default
    private TaxJurisdictionType jurisdictionType = TaxJurisdictionType.PROVINCIAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "sourcing_rule", nullable = false, length = 50)
    @Builder.Default
    private TaxSourcingRule sourcingRule = TaxSourcingRule.DESTINATION;

    @Column(name = "default_currency", nullable = false, length = 10)
    @Builder.Default
    private String defaultCurrency = "INR";

    @Column(name = "reverse_charge_supported", nullable = false)
    @Builder.Default
    private Boolean reverseChargeSupported = false;

    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private String status = "ACTIVE";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
