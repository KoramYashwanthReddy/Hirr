package com.hyrrapp.common.iam.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class IamSecurityCatalogDto {

    private String system;
    private Integer phase;

    private Integer moduleId;
    private String moduleCode;
    private String moduleName;

    private GovernanceDefinition governance;
    private List<InvariantDefinition> invariants;
    private List<PrivilegedOperationDefinition> privilegedOperations;
    private List<SecurityPolicyDefinition> securityPolicies;

    @JsonProperty("module")
    public void unpackModule(Map<String, Object> module) {
        if (module != null) {
            Object id = module.get("id");
            if (id instanceof Number n) {
                this.moduleId = n.intValue();
            }
            this.moduleCode = (String) module.get("code");
            this.moduleName = (String) module.get("name");
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GovernanceDefinition {
        private String architecturePattern;
        private String runtime;
        private String persistence;
        private String securityModel;
        private String antiEscalationStrategy;
        private Boolean auditorZeroMutationGuard;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class InvariantDefinition {
        private String code;
        private String name;
        private String description;
        private String enforcement;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PrivilegedOperationDefinition {
        private String operationCode;
        private String name;
        private String requiredPermission;
        private Boolean requiresStepUpReauth;
        private Integer maxReauthAgeSeconds;
        private Boolean disallowSelfModification;
        private Boolean disallowLastAdminDemotion;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SecurityPolicyDefinition {
        private String policyId;
        private String name;
        private Boolean stepUpReauthEnabled;
        private Integer stepUpTimeoutSeconds;
        private Boolean dualControlRequired;
        private String auditDigestAlgorithm;
    }
}

