package com.hyrrapp.modules.referral.ledger.entity;

import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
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
        name = "referral_ledger_journals",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_jrn_number", columnNames = {"journal_number"}),
                @UniqueConstraint(name = "uk_ref_ledger_jrn_idemp", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_jrn_comp", columnList = "company_id"),
                @Index(name = "idx_ref_ledger_jrn_status", columnList = "posting_status"),
                @Index(name = "idx_ref_ledger_jrn_src", columnList = "source_module, source_event_reference"),
                @Index(name = "idx_ref_ledger_jrn_curr", columnList = "currency"),
                @Index(name = "idx_ref_ledger_jrn_class", columnList = "classification_code"),
                @Index(name = "idx_ref_ledger_jrn_posted_at", columnList = "posted_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerJournalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "journal_number", nullable = false, length = 64)
    private String journalNumber;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "posting_status", nullable = false, length = 32)
    @Builder.Default
    private PostingStatus postingStatus = PostingStatus.POSTED;

    @Column(name = "classification_code", length = 64)
    private String classificationCode;

    @Column(name = "source_module", nullable = false, length = 64)
    private String sourceModule;

    @Column(name = "source_event_reference", nullable = false, length = 128)
    private String sourceEventReference;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "total_debit_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal totalDebitAmount;

    @Column(name = "total_credit_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal totalCreditAmount;

    @Column(name = "entry_count", nullable = false)
    private Integer entryCount;

    @Column(name = "description", length = 512)
    private String description;

    @Column(name = "reversal_of_journal_id")
    private Long reversalOfJournalId;

    @Column(name = "reversed_by_journal_id")
    private Long reversedByJournalId;

    @Column(name = "compensation_reason", columnDefinition = "TEXT")
    private String compensationReason;

    @Column(name = "posted_at", nullable = false)
    @Builder.Default
    private LocalDateTime postedAt = LocalDateTime.now();

    @Column(name = "posted_by_user_id")
    private Long postedByUserId;

    @OneToMany(mappedBy = "journal", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReferralLedgerEntryEntity> entries = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public void addEntry(ReferralLedgerEntryEntity entry) {
        entries.add(entry);
        entry.setJournal(this);
    }
}

