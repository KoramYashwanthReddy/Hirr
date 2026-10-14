package com.hyrrapp.modules.integration.consent.dto;

import com.hyrrapp.modules.integration.consent.model.AuthorizationMethod;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.model.ProviderAuthStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentResponseDto {

    private Long id;
    private String consentKey;
    private Long instanceId;
    private String instanceName;
    private String providerId;
    private IntegrationScope scope;
    private Long companyId;
    private Long userId;
    private Long requestingUserId;
    private String requestingUserName;

    private Set<String> requestedScopes;
    private Set<String> grantedScopes;
    private ConsentStatus status;
    private String accessPurpose;
    private String disclosureVersion;
    private AuthorizationMethod authorizationMethod;
    private ProviderAuthStatus providerAuthStatus;

    private LocalDateTime approvedAt;
    private Long approvedByUserId;
    private String approvedByUserName;

    private LocalDateTime rejectedAt;
    private Long rejectedByUserId;
    private String rejectionReason;

    private LocalDateTime expiresAt;
    private boolean isExpired;

    private LocalDateTime revokedAt;
    private Long revokedByUserId;
    private String revocationReason;
    private String remoteRevocationStatus;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * Whether the authenticated actor has authority to approve/reject/revoke this consent.
     */
    private boolean canManage;
}
