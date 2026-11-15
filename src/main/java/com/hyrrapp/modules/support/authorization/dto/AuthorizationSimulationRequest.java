package com.hyrrapp.modules.support.authorization.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationSimulationRequest {
    private Long userId;
    private String userEmail;
    private String supportRole;

    @NotBlank(message = "Requested permission identifier cannot be blank")
    private String requestedPermission;

    private String scopeType;
    private String scopeId;
    private String resourceType;
    private String resourceId;
    private String resourceCompanyId;
}

