package com.hyrrapp.modules.referral.ledger.entity;

import com.hyrrapp.modules.referral.ledger.enums.MappingStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_account_mappings",
        indexes = {
                @Index(name = "idx_ref_ledger_map_lookup", columnList = "classification_code, company_id, status"),
                @Index(name = "idx_ref_ledger_map_dates", columnList = "effective_from, effective_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerAccountMappingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "classification_code", nullable = false, length = 64)
    private String classificationCode;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "version_number", nullable = false)
    @Builder.Default
    private Integer versionNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private MappingStatus status = MappingStatus.ACTIVE;

    @Column(name = "effective_from", nullable = false)
    @Builder.Default
    private LocalDateTime effectiveFrom = LocalDateTime.now();

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Column(name = "debit_account_code", nullable = false, length = 64)
    private String debitAccountCode;

    @Column(name = "credit_account_code", nullable = false, length = 64)
    private String creditAccountCode;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "description", length = 512)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

