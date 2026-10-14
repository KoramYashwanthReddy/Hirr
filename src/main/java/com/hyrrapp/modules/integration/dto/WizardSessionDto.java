package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.WizardAuthorizationStatus;
import com.hyrrapp.modules.integration.model.WizardSessionStatus;
import com.hyrrapp.modules.integration.model.WizardStage;
import com.hyrrapp.modules.integration.model.WizardValidationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WizardSessionDto {
    private String sessionId;
    private Long userId;
    private String userName;
    private String providerId;
    private String providerName;
    private IntegrationScope scope;
    private Long companyId;
    private String companyName;
    private WizardStage currentStage;
    private int stepNumber;
    private Map<String, Object> configDraft;
    private WizardAuthorizationStatus authorizationStatus;
    private String authorizationRedirectUrl;
    private WizardValidationStatus validationStatus;
    private String validationMessage;
    private Long completedInstanceId;
    private WizardSessionStatus status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
