package com.hyrrapp.modules.referral.privacy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_data_lifecycle_logs",
        indexes = {
                @Index(name = "idx_ref_lifecycle_op_time", columnList = "operation_type, created_at DESC"),
                @Index(name = "idx_ref_lifecycle_user", columnList = "target_user_id, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralDataLifecycleLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "policy_code", length = 64)
    private String policyCode;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "anonymized_count", nullable = false)
    @Builder.Default
    private int anonymizedCount = 0;

    @Column(name = "purged_count", nullable = false)
    @Builder.Default
    private int purgedCount = 0;

    @Column(name = "dry_run", nullable = false)
    @Builder.Default
    private boolean dryRun = false;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "performed_by", length = 120)
    private String performedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

