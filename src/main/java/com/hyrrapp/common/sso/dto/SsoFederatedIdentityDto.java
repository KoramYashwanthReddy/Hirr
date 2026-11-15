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
public class SsoFederatedIdentityDto {
    private Long id;
    private String federatedIdentityId;
    private String configId;
    private Long companyId;
    private Long userId;
    private String externalIssuer;
    private String externalSubject;
    private String email;
    private String firstName;
    private String lastName;
    private String status;
    private Instant firstAuthenticatedAt;
    private Instant lastAuthenticatedAt;
    private Instant createdAt;
    private Instant updatedAt;
}

