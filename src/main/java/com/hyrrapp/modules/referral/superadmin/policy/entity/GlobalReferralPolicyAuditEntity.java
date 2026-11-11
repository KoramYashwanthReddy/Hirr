package com.hyrrapp.modules.referral.superadmin.policy.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "global_referral_policy_audits",
        indexes = {
                @Index(name = "idx_grpa_key", columnList = "policy_key, created_at"),
                @Index(name = "idx_grpa_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GlobalReferralPolicyAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", nullable = false, length = 64)
    private String policyKey;

    @Column(name = "version_number")
    private Integer versionNumber;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "operator_user_id")
    private Long operatorUserId;

    @Column(name = "operator_email", length = 255)
    private String operatorEmail;

    @Column(name = "change_summary", columnDefinition = "TEXT")
    private String changeSummary;

    @Column(name = "diff_json", columnDefinition = "TEXT")
    private String diffJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

