package com.hyrrapp.modules.referral.superadmin.policy.entity;

import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "global_referral_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_grp_key", columnNames = {"policy_key"})
        },
        indexes = {
                @Index(name = "idx_grp_key", columnList = "policy_key"),
                @Index(name = "idx_grp_category", columnList = "category"),
                @Index(name = "idx_grp_status", columnList = "current_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GlobalReferralPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", nullable = false, unique = true, length = 64)
    private String policyKey;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private GlobalPolicyCategory category;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "active_version_number")
    private Integer activeVersionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", nullable = false, length = 32)
    @Builder.Default
    private GlobalPolicyStatus currentStatus = GlobalPolicyStatus.DRAFT;

    @OneToMany(mappedBy = "policy", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("versionNumber DESC")
    @Builder.Default
    private List<GlobalReferralPolicyVersionEntity> versions = new ArrayList<>();

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

