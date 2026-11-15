package com.hyrrapp.common.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_privileged_operation_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivilegedOperationPolicyEntity {

    @Id
    @Column(name = "operation_code", length = 64)
    private String operationCode;

    @Column(name = "operation_name", length = 128, nullable = false)
    private String operationName;

    @Column(name = "required_permission", length = 64, nullable = false)
    private String requiredPermission;

    @Column(name = "requires_step_up_reauth", nullable = false)
    @Builder.Default
    private Boolean requiresStepUpReauth = true;

    @Column(name = "max_reauth_age_seconds", nullable = false)
    @Builder.Default
    private Integer maxReauthAgeSeconds = 900;

    @Column(name = "disallow_self_modification", nullable = false)
    @Builder.Default
    private Boolean disallowSelfModification = true;

    @Column(name = "disallow_last_admin_demotion", nullable = false)
    @Builder.Default
    private Boolean disallowLastAdminDemotion = false;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (requiresStepUpReauth == null) requiresStepUpReauth = true;
        if (maxReauthAgeSeconds == null) maxReauthAgeSeconds = 900;
        if (disallowSelfModification == null) disallowSelfModification = true;
        if (disallowLastAdminDemotion == null) disallowLastAdminDemotion = false;
    }
}

