package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoScimCredentialDto {
    private Long id;
    private String credentialId;
    private String configId;
    private Long companyId;
    private String name;
    private String tokenPreview;
    private String status;
    private Instant expiresAt;
    private Instant lastUsedAt;
    private String createdBy;
    private Instant createdAt;
}

