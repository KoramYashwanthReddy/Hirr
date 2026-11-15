package com.hyrrapp.modules.support.authorization.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationDecision {
    private boolean allowed;
    private String permissionId;
    private String denialReason;
    private String evaluatedRole;
    private String evaluatedScopeType;
    private String evaluatedScopeId;
    private String timestamp;
}

