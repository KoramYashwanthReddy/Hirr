package com.hyrrapp.identity.dto;

import lombok.Builder;

@Builder
public record TwoFactorStatusResponse(boolean twoFactorEnabled, String maskedEmail) {}
