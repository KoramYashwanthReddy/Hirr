package com.hyrrapp.modules.billing.seat;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_seat_allocations",
        indexes = {
                @Index(name = "idx_seat_alloc_company_status", columnList = "company_id, status"),
                @Index(name = "idx_seat_alloc_member", columnList = "company_member_id"),
                @Index(name = "idx_seat_alloc_user", columnList = "user_id"),
                @Index(name = "idx_seat_alloc_billing_acc", columnList = "billing_account_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanySeatAllocationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "billing_account_id")
    private BillingAccountEntity billingAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subscription_id")
    private SubscriptionEntity subscription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_member_id", nullable = false)
    private CompanyMember companyMember;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "seat_type", nullable = false, length = 50)
    @Builder.Default
    private String seatType = "RECRUITER_SEAT";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private SeatAllocationStatus status = SeatAllocationStatus.ALLOCATED;

    @Column(name = "allocated_at", nullable = false)
    @Builder.Default
    private LocalDateTime allocatedAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "allocated_by_user_id")
    private User allocatedByUser;

    @Column(name = "allocated_by_email", length = 150)
    private String allocatedByEmail;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "released_by_user_id")
    private User releasedByUser;

    @Column(name = "release_reason", length = 500)
    private String releaseReason;

    @Column(name = "notes", length = 500)
    private String notes;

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
        if (allocatedAt == null) {
            allocatedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = SeatAllocationStatus.ALLOCATED;
        }
        if (seatType == null || seatType.isBlank()) {
            seatType = "RECRUITER_SEAT";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
