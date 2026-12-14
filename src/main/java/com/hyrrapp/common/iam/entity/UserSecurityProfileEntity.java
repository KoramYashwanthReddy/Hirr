package com.hyrrapp.common.iam.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSecurityProfileEntity {

    private Long userId;

    @Builder.Default
    private Boolean mfaEnforcedForRole = false;

    @Builder.Default
    private Boolean mfaEnabled = false;

    private Instant lastPasswordChange;

    @Builder.Default
    private Integer failedLoginCount = 0;

    private Instant lockedUntil;

    private Instant sessionsRevokedBefore;

    private String securityFlags;

    private Instant updatedAt;

    public void onUpdate() {
        this.updatedAt = Instant.now();
        if (mfaEnforcedForRole == null) mfaEnforcedForRole = false;
        if (mfaEnabled == null) mfaEnabled = false;
        if (failedLoginCount == null) failedLoginCount = 0;
    }

    @JsonIgnore
    public boolean isLocked() {
        return lockedUntil != null && Instant.now().isBefore(lockedUntil);
    }
}

