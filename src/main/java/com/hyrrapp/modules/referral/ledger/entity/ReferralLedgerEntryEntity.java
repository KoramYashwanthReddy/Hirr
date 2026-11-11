package com.hyrrapp.modules.referral.ledger.entity;

import com.hyrrapp.modules.referral.ledger.enums.EntryDirection;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_entries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_entry_seq", columnNames = {"journal_id", "entry_sequence"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_entry_jrn", columnList = "journal_id"),
                @Index(name = "idx_ref_ledger_entry_acct", columnList = "account_code, currency"),
                @Index(name = "idx_ref_ledger_entry_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ledger_entry_dir", columnList = "direction")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_id", nullable = false)
    private ReferralLedgerJournalEntity journal;

    @Column(name = "entry_sequence", nullable = false)
    private Integer entrySequence;

    @Column(name = "account_code", nullable = false, length = 64)
    private String accountCode;

    @Column(name = "account_name", nullable = false, length = 128)
    private String accountName;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 16)
    private EntryDirection direction;

    @Column(name = "amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "memo", length = 255)
    private String memo;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

