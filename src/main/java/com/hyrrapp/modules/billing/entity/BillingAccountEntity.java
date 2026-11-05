package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_billing_account_number", columnNames = {"account_number"}),
                @UniqueConstraint(name = "uq_billing_account_user", columnNames = {"user_id", "account_type"}),
                @UniqueConstraint(name = "uq_billing_account_company", columnNames = {"company_id", "account_type"})
        },
        indexes = {
                @Index(name = "idx_billing_account_user", columnList = "user_id"),
                @Index(name = "idx_billing_account_company", columnList = "company_id"),
                @Index(name = "idx_billing_account_type", columnList = "account_type"),
                @Index(name = "idx_billing_account_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, unique = true, length = 100)
    private String accountNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 30)
    private BillingAccountType accountType;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "billing_name", nullable = false, length = 150)
    private String billingName;

    @Column(name = "billing_email", nullable = false, length = 150)
    private String billingEmail;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "billing_phone", length = 255)
    private String billingPhone;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "billing_address", length = 500)
    private String billingAddress;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "tax_id", length = 255)
    private String taxId;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private BillingAccountStatus status = BillingAccountStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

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
        if (currency == null || currency.isBlank()) {
            currency = "INR";
        }
        if (status == null) {
            status = BillingAccountStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
