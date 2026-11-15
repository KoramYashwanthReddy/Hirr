package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSecurityProfileDto {
    private Long userId;
    private Boolean mfaEnforcedForRole;
    private Boolean mfaEnabled;
    private Instant lastPasswordChange;
    private Integer failedLoginCount;
    private Instant lockedUntil;
    private Instant sessionsRevokedBefore;
    private String securityFlags;
    private Instant updatedAt;
}

