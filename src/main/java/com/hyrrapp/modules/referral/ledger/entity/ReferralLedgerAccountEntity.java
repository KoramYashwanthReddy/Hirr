package com.hyrrapp.modules.referral.ledger.entity;

import com.hyrrapp.modules.referral.ledger.enums.AccountStatus;
import com.hyrrapp.modules.referral.ledger.enums.AccountType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_accounts",
        indexes = {
                @Index(name = "idx_ref_ledger_acct_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ledger_acct_type", columnList = "account_type"),
                @Index(name = "idx_ref_ledger_acct_parent", columnList = "parent_account_id"),
                @Index(name = "idx_ref_ledger_acct_status", columnList = "status"),
                @Index(name = "idx_ref_ledger_acct_path", columnList = "account_path")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "account_code", nullable = false, length = 64)
    private String accountCode;

    @Column(name = "account_name", nullable = false, length = 128)
    private String accountName;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 32)
    private AccountType accountType;

    @Column(name = "account_subtype", length = 64)
    private String accountSubtype;

    @Column(name = "parent_account_id")
    private Long parentAccountId;

    @Column(name = "account_path", nullable = false, length = 255)
    @Builder.Default
    private String accountPath = "/";

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(name = "is_posting_allowed", nullable = false)
    @Builder.Default
    private Boolean isPostingAllowed = true;

    @Column(name = "is_system_account", nullable = false)
    @Builder.Default
    private Boolean isSystemAccount = false;

    @Column(name = "description", length = 512)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

