package com.hyrrapp.modules.integration.consent.dto;

import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.model.ProviderAuthStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentStatusEvaluationDto {

    private Long instanceId;
    private boolean authorized;
    private ConsentStatus status;
    private Set<String> effectiveScopes;
    private boolean hasPendingRequest;
    private String consentKey;
    private LocalDateTime expiresAt;
    private ProviderAuthStatus providerAuthStatus;
    private String denialReason;
}
