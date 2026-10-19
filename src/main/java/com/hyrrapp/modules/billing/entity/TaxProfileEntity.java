package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_tax_profiles",
        indexes = {
                @Index(name = "idx_tax_profiles_account", columnList = "billing_account_id"),
                @Index(name = "idx_tax_profiles_company", columnList = "company_id"),
                @Index(name = "idx_tax_profiles_user", columnList = "user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false, unique = true)
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "country_code", nullable = false, length = 2)
    @Builder.Default
    private String countryCode = "IN";

    @Column(name = "state_region_code", length = 20)
    private String stateRegionCode;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "postal_code", length = 30)
    private String postalCode;

    @Column(name = "address_line1", length = 300)
    private String addressLine1;

    @Column(name = "address_line2", length = 300)
    private String addressLine2;

    @Column(name = "tax_id", length = 100)
    private String taxId;

    @Column(name = "tax_id_type", length = 50)
    @Builder.Default
    private String taxIdType = "STANDARD";

    @Enumerated(EnumType.STRING)
    @Column(name = "tax_registration_status", nullable = false, length = 50)
    @Builder.Default
    private TaxRegistrationStatus taxRegistrationStatus = TaxRegistrationStatus.UNVERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(name = "customer_classification", nullable = false, length = 50)
    @Builder.Default
    private TaxCustomerClassification customerClassification = TaxCustomerClassification.INDIVIDUAL_B2C;

    @Column(name = "exemption_certificate_number", length = 100)
    private String exemptionCertificateNumber;

    @Column(name = "exemption_reason", length = 300)
    private String exemptionReason;

    @Column(name = "exemption_expires_at")
    private LocalDateTime exemptionExpiresAt;

    @Column(name = "verification_notes", length = 500)
    private String verificationNotes;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
