package com.hyrrapp.modules.auth.dto;

import java.time.Instant;

public record TrustedDeviceDto(
        Long id,
        String deviceName,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt,
        boolean currentDevice) {
}
