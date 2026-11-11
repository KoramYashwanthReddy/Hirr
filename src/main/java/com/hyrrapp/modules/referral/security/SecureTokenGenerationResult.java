package com.hyrrapp.modules.referral.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecureTokenGenerationResult {
    private String tokenValue;
    private int entropyBits;
    private String formatVersion;
    private LocalDateTime generatedAt;
}

