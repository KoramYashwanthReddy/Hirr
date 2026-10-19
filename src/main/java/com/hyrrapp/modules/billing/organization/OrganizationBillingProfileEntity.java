package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_organization_profiles",
        indexes = {
                @Index(name = "idx_org_profile_company", columnList = "company_id"),
                @Index(name = "idx_org_profile_account", columnList = "billing_account_id"),
                @Index(name = "idx_org_profile_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganizationBillingProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false, unique = true)
    private Company company;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "billing_account_id", nullable = false)
    private BillingAccountEntity billingAccount;

    @Column(name = "legal_company_name", nullable = false, length = 200)
    private String legalCompanyName;

    @Column(name = "tax_id", length = 50)
    private String taxId;

    @Column(name = "tax_id_type", length = 50)
    @Builder.Default
    private String taxIdType = "GSTIN";

    @Column(name = "billing_contact_name", nullable = false, length = 150)
    private String billingContactName;

    @Column(name = "billing_contact_email", nullable = false, length = 150)
    private String billingContactEmail;

    @Column(name = "billing_contact_phone", length = 30)
    private String billingContactPhone;

    @Column(name = "billing_address_line1", nullable = false, length = 255)
    private String billingAddressLine1;

    @Column(name = "billing_address_line2", length = 255)
    private String billingAddressLine2;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "state_or_province", length = 100)
    private String stateOrProvince;

    @Column(name = "postal_code", nullable = false, length = 20)
    private String postalCode;

    @Column(name = "country_code", nullable = false, length = 10)
    @Builder.Default
    private String countryCode = "IN";

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (countryCode == null || countryCode.isBlank()) {
            countryCode = "IN";
        }
        if (currency == null || currency.isBlank()) {
            currency = "INR";
        }
        if (status == null || status.isBlank()) {
            status = "ACTIVE";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
