package com.hyrrapp.modules.auth.dto;

import com.hyrrapp.modules.auth.entity.RefreshToken;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
@AllArgsConstructor
public class RefreshTokenResult {
    private final String rawToken;
    private final String tokenHash;
    private final String sessionId;
    private final Instant expiresAt;
    private final RefreshToken entity;
}
