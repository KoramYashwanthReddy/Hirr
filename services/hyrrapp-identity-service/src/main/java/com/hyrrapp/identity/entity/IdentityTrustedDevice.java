package com.hyrrapp.identity.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Identity-owned mapping for the canonical auth_trusted_devices relation. */
@Getter
@Setter
@NoArgsConstructor
public class IdentityTrustedDevice {
    private Long id;

    private Long userId;
    private String tokenHash;
    private String deviceName;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant lastUsedAt;
    private Instant revokedAt;
}
