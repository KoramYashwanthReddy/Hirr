package com.hyrrapp.common.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_user_security_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSecurityProfileEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "mfa_enforced_for_role", nullable = false)
    @Builder.Default
    private Boolean mfaEnforcedForRole = false;

    @Column(name = "mfa_enabled", nullable = false)
    @Builder.Default
    private Boolean mfaEnabled = false;

    @Column(name = "last_password_change")
    private Instant lastPasswordChange;

    @Column(name = "failed_login_count", nullable = false)
    @Builder.Default
    private Integer failedLoginCount = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "sessions_revoked_before")
    private Instant sessionsRevokedBefore;

    @Column(name = "security_flags", length = 255)
    private String securityFlags;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
        if (mfaEnforcedForRole == null) mfaEnforcedForRole = false;
        if (mfaEnabled == null) mfaEnabled = false;
        if (failedLoginCount == null) failedLoginCount = 0;
    }

    public boolean isLocked() {
        return lockedUntil != null && Instant.now().isBefore(lockedUntil);
    }
}

