package com.hyrrapp.common.iam.pam;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;

@Entity
@Table(name = "iam_privileged_eligibilities")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedEligibilityEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "principal_id", nullable = false)
    private Long principalId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private PamScopeType scopeType;

    @Column(name = "resource_type", length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 120)
    private String resourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private PamTargetType targetType;

    @Column(name = "canonical_identifier", nullable = false, length = 180)
    private String canonicalIdentifier;

    @Enumerated(EnumType.STRING)
    @Column(name = "allowed_mode", nullable = false, length = 20)
    private AllowedMode allowedMode;

    @Column(name = "max_duration_minutes", nullable = false)
    private int maxDurationMinutes;

    @Column(name = "requires_step_up", nullable = false)
    @Builder.Default
    private boolean requiresStepUp = true;

    @Column(name = "required_approvers", nullable = false)
    @Builder.Default
    private int requiredApprovers = 2;

    @Column(name = "requires_security_governance", nullable = false)
    @Builder.Default
    private boolean requiresSecurityGovernance = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private EligibilityStatus status = EligibilityStatus.ACTIVE;

    @Column(name = "valid_from", nullable = false)
    private Instant validFrom;

    @Column(name = "valid_until")
    private Instant validUntil;

    @Column(name = "granted_by", nullable = false)
    private Long grantedBy;

    @Column(name = "approval_reference", nullable = false, length = 160)
    private String approvalReference;

    @Column(nullable = false, length = 500)
    private String justification;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
