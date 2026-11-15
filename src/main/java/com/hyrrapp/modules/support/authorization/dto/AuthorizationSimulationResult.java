package com.hyrrapp.modules.support.authorization.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizationSimulationResult {
    private boolean allowed;
    private String decision;
    private String permissionId;
    private String evaluatedRole;
    private String evaluatedScopeType;
    private String evaluatedScopeId;
    private String reason;
    private List<String> appliedRules;
    private List<String> securityGuarantees;
    private String evaluationTimestamp;
}

