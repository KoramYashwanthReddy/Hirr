package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordIncidentActionRequest {

    @NotBlank(message = "Action type cannot be blank")
    private String actionType; // REVOKE_CREDENTIAL, DISABLE_INTEGRATION, RESTRICT_ACCOUNT, INVALIDATE_SESSIONS, ROTATE_ENCRYPTION_KEY, MANUAL_REMEDIATION

    @NotBlank(message = "Target resource cannot be blank")
    private String targetResource;

    private String executionResult;
}

