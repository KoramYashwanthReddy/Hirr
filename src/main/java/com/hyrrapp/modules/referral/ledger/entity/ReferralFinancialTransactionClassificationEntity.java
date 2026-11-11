package com.hyrrapp.modules.referral.ledger.entity;

import com.hyrrapp.modules.referral.ledger.enums.TransactionClassificationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_financial_transaction_classifications",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_fin_txn_cls_code", columnNames = {"classification_code"})
        },
        indexes = {
                @Index(name = "idx_ref_fin_txn_cls_mod", columnList = "source_module"),
                @Index(name = "idx_ref_fin_txn_cls_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralFinancialTransactionClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "classification_code", nullable = false, length = 64)
    private String classificationCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "source_module", nullable = false, length = 64)
    private String sourceModule;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private TransactionClassificationStatus status = TransactionClassificationStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

