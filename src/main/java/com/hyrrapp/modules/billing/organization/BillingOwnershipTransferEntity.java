package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_ownership_transfers",
        indexes = {
                @Index(name = "idx_ownership_transfer_company", columnList = "company_id"),
                @Index(name = "idx_ownership_transfer_token", columnList = "transfer_token"),
                @Index(name = "idx_ownership_transfer_status", columnList = "status"),
                @Index(name = "idx_ownership_transfer_target_user", columnList = "target_owner_user_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingOwnershipTransferEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "billing_account_id", nullable = false)
    private BillingAccountEntity billingAccount;

    @Column(name = "transfer_token", nullable = false, unique = true, length = 64)
    private String transferToken;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_owner_user_id", nullable = false)
    private User currentOwnerUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_owner_user_id", nullable = false)
    private User targetOwnerUser;

    @Column(name = "target_owner_email", nullable = false, length = 150)
    private String targetOwnerEmail;

    @Column(name = "reason", length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private BillingOwnershipTransferStatus status = BillingOwnershipTransferStatus.PENDING;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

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
        if (status == null) {
            status = BillingOwnershipTransferStatus.PENDING;
        }
        if (expiresAt == null) {
            expiresAt = LocalDateTime.now().plusDays(7);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
